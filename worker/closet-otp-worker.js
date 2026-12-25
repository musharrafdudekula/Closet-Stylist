// Closet Stylist – 6-digit Email OTP Verification Worker (Cloudflare Worker, free tier)
//
// Endpoints:
//   GET  /health      -> service readiness check (never leaks secrets)
//   POST /otp/send    -> sends a 6-digit OTP to the signed-in user's Firebase email
//   POST /otp/verify  -> verifies the 6-digit OTP (constant-time HMAC check, max 5 tries)
//   GET  /otp/status  -> checks if the signed-in user's email is verified
//
// All /otp/* routes require:
//   Authorization: Bearer <Firebase ID token of the signed-in user>
//
// Cloudflare Worker dashboard configuration:
//   Bindings  -> KV namespace -> variable name: OTP_STORE   (required)
//   Variables -> FIREBASE_PROJECT_ID = <your-firebase-project-id>   (required)
//   Variables -> OTP_FROM_EMAIL = "Closet Stylist <no-reply@yourdomain.com>"   (required)
//   Secrets   -> RESEND_API_KEY = <your-resend-api-key>   (required, free tier at resend.com)
//   Secrets   -> OTP_SECRET = <long-random-string-for-hmac>   (required)
//   Secrets   -> FIREBASE_SERVICE_ACCOUNT_JSON = <optional-service-account-json>
//                (if set, sets emailVerified=true directly on Firebase Auth)

const JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const OTP_TTL_SEC = 600;         // 10 minutes
const RESEND_COOLDOWN_SEC = 60;  // 1 minute between sends
const MAX_SENDS_PER_HOUR = 5;
const MAX_VERIFY_ATTEMPTS = 5;

let jwksCache = { keys: null, expires: 0 };

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return json({
        ok: true,
        kv: Boolean(env.OTP_STORE),
        email: Boolean(env.RESEND_API_KEY && env.OTP_FROM_EMAIL),
        secret: Boolean(env.OTP_SECRET),
        firebaseAdmin: Boolean(env.FIREBASE_SERVICE_ACCOUNT_JSON),
      });
    }

    if (!env.FIREBASE_PROJECT_ID || !env.OTP_STORE || !env.OTP_SECRET) {
      return json(
        { code: "MISCONFIGURED", message: "OTP Worker is missing required configuration." },
        500,
      );
    }

    // Authenticate caller using their Firebase ID token (never trust client-supplied email/uid)
    const auth = request.headers.get("Authorization") || "";
    const idToken = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
    let claims;
    try {
      claims = await verifyFirebaseIdToken(idToken, env.FIREBASE_PROJECT_ID);
    } catch {
      return json({ code: "UNAUTHORIZED", message: "Sign in again, then retry." }, 401);
    }

    const uid = claims.sub;
    const email = typeof claims.email === "string" ? claims.email.trim().toLowerCase() : "";
    if (!email || !email.includes("@")) {
      return json({ code: "BAD_REQUEST", message: "Account has no valid email address." }, 400);
    }

    if (request.method === "GET" && url.pathname === "/otp/status") {
      if (claims.email_verified === true) {
        return json({ verified: true });
      }
      const saved = await env.OTP_STORE.get(verifiedKey(uid), "json");
      const matches = Boolean(saved && saved.email === email && saved.verified === true);
      return json({ verified: matches });
    }

    if (request.method === "POST" && url.pathname === "/otp/send") {
      if (!env.RESEND_API_KEY || !env.OTP_FROM_EMAIL) {
        return json(
          { code: "MISCONFIGURED", message: "Email delivery is not configured yet." },
          500,
        );
      }

      if (claims.email_verified === true) {
        return json({ alreadyVerified: true, sent: false });
      }

      const nowMs = Date.now();

      // Cooldown check (60s)
      const cooldown = await env.OTP_STORE.get(cooldownKey(uid));
      if (cooldown) {
        const untilMs = parseInt(cooldown, 10) || 0;
        const waitSec = Math.max(1, Math.ceil((untilMs - nowMs) / 1000));
        if (untilMs > nowMs) {
          return json(
            {
              code: "COOLDOWN",
              message: `Please wait ${waitSec}s before requesting a new code.`,
              cooldownSec: waitSec,
            },
            429,
          );
        }
      }

      // Hourly cap (5/hour per UID)
      const hourBucket = Math.floor(nowMs / 3_600_000);
      const rateKey = `rate:${uid}:${hourBucket}`;
      const sentCount = parseInt((await env.OTP_STORE.get(rateKey)) || "0", 10) || 0;
      if (sentCount >= MAX_SENDS_PER_HOUR) {
        return json(
          {
            code: "RATE_LIMITED",
            message: "Too many codes requested. Please try again in an hour.",
            cooldownSec: 3600,
          },
          429,
        );
      }

      const code = generateSixDigitOtp();
      const hashHex = await hmacSha256Hex(env.OTP_SECRET, `${uid}:${email}:${code}`);

      const record = {
        hash: hashHex,
        email,
        attempts: 0,
        expiresAt: nowMs + OTP_TTL_SEC * 1000,
      };

      // Send email first so failed sends do not consume cooldown/quota
      try {
        await sendOtpEmailViaResend(env, email, code);
      } catch (e) {
        const detail = String((e && e.message) || e).slice(0, 120);
        return json(
          { code: "EMAIL_FAILED", message: "Could not send verification email. Try again.", detail },
          502,
        );
      }

      await Promise.all([
        env.OTP_STORE.put(otpKey(uid), JSON.stringify(record), { expirationTtl: OTP_TTL_SEC }),
        env.OTP_STORE.put(cooldownKey(uid), String(nowMs + RESEND_COOLDOWN_SEC * 1000), {
          expirationTtl: RESEND_COOLDOWN_SEC,
        }),
        env.OTP_STORE.put(rateKey, String(sentCount + 1), { expirationTtl: 3600 }),
      ]);

      return json({
        sent: true,
        cooldownSec: RESEND_COOLDOWN_SEC,
        expiresInSec: OTP_TTL_SEC,
      });
    }

    if (request.method === "POST" && url.pathname === "/otp/verify") {
      let body;
      try {
        body = await request.json();
      } catch {
        return json({ code: "BAD_REQUEST", message: "Expected JSON body." }, 400);
      }

      const code = typeof body?.code === "string" ? body.code.trim() : "";
      if (!/^\d{6}$/.test(code)) {
        return json({ code: "INVALID_CODE", message: "Enter the 6-digit code from your email." }, 400);
      }

      const record = await env.OTP_STORE.get(otpKey(uid), "json");
      if (!record || record.email !== email) {
        return json(
          { code: "OTP_EXPIRED", message: "Code expired or not requested. Send a new code." },
          400,
        );
      }

      const nowMs = Date.now();
      if (typeof record.expiresAt !== "number" || nowMs > record.expiresAt) {
        await env.OTP_STORE.delete(otpKey(uid));
        return json({ code: "OTP_EXPIRED", message: "Code expired. Send a new code." }, 400);
      }

      const attempts = Number.isInteger(record.attempts) ? record.attempts : 0;
      if (attempts >= MAX_VERIFY_ATTEMPTS) {
        await env.OTP_STORE.delete(otpKey(uid));
        return json(
          { code: "LOCKED", message: "Too many wrong attempts. Request a new code." },
          429,
        );
      }

      const candidateHex = await hmacSha256Hex(env.OTP_SECRET, `${uid}:${email}:${code}`);
      const ok = timingSafeEqualHex(candidateHex, String(record.hash || ""));
      if (!ok) {
        const nextAttempts = attempts + 1;
        if (nextAttempts >= MAX_VERIFY_ATTEMPTS) {
          await env.OTP_STORE.delete(otpKey(uid));
          return json(
            { code: "LOCKED", message: "Too many wrong attempts. Request a new code." },
            429,
          );
        }
        const remainingTtl = Math.max(60, Math.ceil((record.expiresAt - nowMs) / 1000));
        await env.OTP_STORE.put(
          otpKey(uid),
          JSON.stringify({ ...record, attempts: nextAttempts }),
          { expirationTtl: remainingTtl },
        );
        const left = MAX_VERIFY_ATTEMPTS - nextAttempts;
        return json(
          {
            code: "INVALID_CODE",
            message: `That code didn't match. ${left} ${left === 1 ? "try" : "tries"} left.`,
            attemptsRemaining: left,
          },
          400,
        );
      }

      // Valid OTP -> consume immediately (single-use)
      await Promise.all([
        env.OTP_STORE.delete(otpKey(uid)),
        env.OTP_STORE.put(
          verifiedKey(uid),
          JSON.stringify({ email, verified: true, verifiedAt: nowMs }),
        ),
      ]);

      // Optional: promote emailVerified=true directly inside Firebase Auth
      let firebaseUpdated = false;
      if (env.FIREBASE_SERVICE_ACCOUNT_JSON) {
        try {
          await markFirebaseEmailVerified(env.FIREBASE_SERVICE_ACCOUNT_JSON, uid);
          firebaseUpdated = true;
        } catch {
          firebaseUpdated = false;
        }
      }

      return json({ verified: true, firebaseUpdated });
    }

    return json({ code: "NOT_FOUND", message: "Unknown route." }, 404);
  },
};

// ---------- helpers ----------

function otpKey(uid) {
  return `otp:${uid}`;
}

function cooldownKey(uid) {
  return `cd:${uid}`;
}

function verifiedKey(uid) {
  return `verified:${uid}`;
}

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
  });
}

// Uniform CSPRNG 6-digit code via rejection sampling (avoids modulo bias)
function generateSixDigitOtp() {
  const limit = 4_294_000_000; // Largest multiple of 1_000_000 <= 2^32
  const buf = new Uint32Array(1);
  while (true) {
    crypto.getRandomValues(buf);
    if (buf[0] < limit) {
      return String(buf[0] % 1_000_000).padStart(6, "0");
    }
  }
}

async function hmacSha256Hex(secret, message) {
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = new Uint8Array(await crypto.subtle.sign("HMAC", key, enc.encode(message)));
  return Array.from(sig, (b) => b.toString(16).padStart(2, "0")).join("");
}

function timingSafeEqualHex(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

async function sendOtpEmailViaResend(env, toEmail, code) {
  const res = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${env.RESEND_API_KEY}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      from: env.OTP_FROM_EMAIL,
      to: [toEmail],
      subject: `${code} is your Closet Stylist verification code`,
      text: `Your Closet Stylist verification code is ${code}.\n\nIt expires in 10 minutes. If you didn't request this, you can safely ignore this email.`,
      html: `<div style="font-family:-apple-system,Segoe UI,Roboto,sans-serif;max-width:440px;margin:0 auto;padding:24px;color:#12161F;">
        <h2 style="margin:0 0 8px;">Verify your email</h2>
        <p style="margin:0 0 20px;color:#5F636F;">Enter this code in Closet Stylist to finish creating your account:</p>
        <div style="font-size:32px;font-weight:700;letter-spacing:8px;text-align:center;padding:18px;border-radius:16px;background:#FBF7F7;border:1px solid #E1DED7;">${code}</div>
        <p style="margin:20px 0 0;font-size:13px;color:#5F636F;">This code expires in 10 minutes. If you didn't request this, you can safely ignore this email.</p>
      </div>`,
    }),
  });
  if (!res.ok) {
    throw new Error(`Resend HTTP ${res.status}`);
  }
}

// ---------- Firebase ID token verification (RS256) ----------

function b64urlToBytes(s) {
  s = s.replace(/-/g, "+").replace(/_/g, "/");
  while (s.length % 4) s += "=";
  const bin = atob(s);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

function bytesToB64url(bytes) {
  let bin = "";
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function getGoogleKeys() {
  const now = Date.now();
  if (jwksCache.keys && now < jwksCache.expires) return jwksCache.keys;
  const res = await fetch(JWKS_URL);
  if (!res.ok) throw new Error("Could not load Google signing keys");
  const data = await res.json();
  const maxAge = /max-age=(\d+)/.exec(res.headers.get("cache-control") || "");
  jwksCache = {
    keys: data.keys || [],
    expires: now + (maxAge ? parseInt(maxAge[1], 10) : 3600) * 1000,
  };
  return jwksCache.keys;
}

async function verifyFirebaseIdToken(token, projectId, nowSec = Math.floor(Date.now() / 1000)) {
  const parts = (token || "").split(".");
  if (parts.length !== 3) throw new Error("malformed token");
  const header = JSON.parse(new TextDecoder().decode(b64urlToBytes(parts[0])));
  const payload = JSON.parse(new TextDecoder().decode(b64urlToBytes(parts[1])));
  if (header.alg !== "RS256" || !header.kid) throw new Error("bad header");
  if (payload.aud !== projectId) throw new Error("wrong audience");
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) throw new Error("wrong issuer");
  if (!payload.sub || typeof payload.sub !== "string") throw new Error("no subject");
  if (typeof payload.exp !== "number" || payload.exp < nowSec - 60) throw new Error("expired");
  if (typeof payload.iat !== "number" || payload.iat > nowSec + 300) throw new Error("issued in future");
  const jwk = (await getGoogleKeys()).find((k) => k.kid === header.kid);
  if (!jwk) throw new Error("unknown key");
  const key = await crypto.subtle.importKey(
    "jwk",
    { kty: jwk.kty, n: jwk.n, e: jwk.e, alg: "RS256", ext: true },
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"],
  );
  const ok = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    key,
    b64urlToBytes(parts[2]),
    new TextEncoder().encode(`${parts[0]}.${parts[1]}`),
  );
  if (!ok) throw new Error("bad signature");
  return payload;
}

// ---------- Optional Firebase Auth Admin update (emailVerified = true) ----------

function pemToDer(pem) {
  const b64 = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

async function markFirebaseEmailVerified(serviceAccountJsonStr, uid) {
  const sa = JSON.parse(serviceAccountJsonStr);
  const nowSec = Math.floor(Date.now() / 1000);
  const enc = new TextEncoder();
  const headerB64 = bytesToB64url(enc.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })));
  const claimB64 = bytesToB64url(
    enc.encode(
      JSON.stringify({
        iss: sa.client_email,
        scope: "https://www.googleapis.com/auth/identitytoolkit",
        aud: "https://oauth2.googleapis.com/token",
        iat: nowSec,
        exp: nowSec + 300,
      }),
    ),
  );
  const signingInput = `${headerB64}.${claimB64}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = new Uint8Array(
    await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, enc.encode(signingInput)),
  );
  const assertion = `${signingInput}.${bytesToB64url(sig)}`;

  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: `grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer&assertion=${encodeURIComponent(assertion)}`,
  });
  if (!tokenRes.ok) throw new Error("token exchange failed");
  const { access_token: accessToken } = await tokenRes.json();

  const updateRes = await fetch(
    `https://identitytoolkit.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/accounts:update`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ localId: uid, emailVerified: true }),
    },
  );
  if (!updateRes.ok) throw new Error("accounts:update failed");
}
