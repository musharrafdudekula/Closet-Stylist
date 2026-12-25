// Closet Stylist – mannequin render proxy (Cloudflare Worker, free plan)
//
// The Android app sends: POST /render  (multipart/form-data)
//   Authorization: Bearer <Firebase ID token of the signed-in user>
//   fields: prompt (text), image (PNG reference, smaller than 512x512)
// The Worker checks the user is signed in to YOUR Firebase project, applies daily limits,
// runs FLUX.2 [klein] 4B through the Workers AI binding (no API token needed) and returns
// { image: "<base64>" }.
//
// Dashboard settings for this Worker:
//   Bindings  → Workers AI  → variable name: AI
//   Bindings  → KV namespace → variable name: LIMITS   (optional but recommended)
//   Variables → FIREBASE_PROJECT_ID = <your-firebase-project-id>
//   Variables → USER_DAILY_LIMIT = 20,  SHARED_DAILY_LIMIT = 75   (optional)

const MODEL = "@cf/black-forest-labs/flux-2-klein-4b";
const JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const MAX_PROMPT_CHARS = 2000;
const MAX_IMAGE_BYTES = 1_500_000;

let jwksCache = { keys: null, expires: 0 };

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, model: MODEL, ai: Boolean(env.AI), limits: Boolean(env.LIMITS) });
    }
    if (request.method !== "POST" || url.pathname !== "/render") {
      return json({ code: "NOT_FOUND", message: "Use POST /render" }, 404);
    }
    if (!env.AI) return json({ code: "MISCONFIGURED", message: "Workers AI binding 'AI' is missing." }, 500);
    if (!env.FIREBASE_PROJECT_ID) {
      return json({ code: "MISCONFIGURED", message: "FIREBASE_PROJECT_ID variable is missing." }, 500);
    }

    // 1. Who is calling?
    const auth = request.headers.get("Authorization") || "";
    const idToken = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
    let uid;
    try {
      uid = await verifyFirebaseIdToken(idToken, env.FIREBASE_PROJECT_ID);
    } catch (e) {
      return json({ code: "UNAUTHORIZED", message: "Sign in again, then retry." }, 401);
    }

    // 2. Read and check the request
    let form;
    try {
      form = await request.formData();
    } catch {
      return json({ code: "BAD_REQUEST", message: "Send multipart/form-data with prompt and image." }, 400);
    }
    const prompt = String(form.get("prompt") || "").trim().slice(0, MAX_PROMPT_CHARS);
    const image = form.get("image");
    if (!prompt) return json({ code: "BAD_REQUEST", message: "prompt is required." }, 400);
    if (!image || typeof image === "string") {
      return json({ code: "BAD_REQUEST", message: "image (PNG) is required." }, 400);
    }
    const bytes = new Uint8Array(await image.arrayBuffer());
    if (bytes.length > MAX_IMAGE_BYTES) return json({ code: "BAD_REQUEST", message: "image is too large." }, 400);
    const size = pngSize(bytes);
    if (!size) return json({ code: "BAD_REQUEST", message: "image must be a PNG." }, 400);
    if (size.width >= 512 || size.height >= 512) {
      return json({ code: "BAD_REQUEST", message: "image must be smaller than 512x512." }, 400);
    }

    // 3. Daily limits (UTC day, same as Cloudflare's free allowance)
    const day = new Date().toISOString().slice(0, 10);
    const resetAt = nextUtcMidnight();
    const userLimit = toInt(env.USER_DAILY_LIMIT, 20);
    const sharedLimit = toInt(env.SHARED_DAILY_LIMIT, 75);
    const exempt = String(env.EXEMPT_UIDS || "").split(",").map((s) => s.trim()).filter(Boolean);
    const userKey = `u:${uid}:${day}`;
    const sharedKey = `all:${day}`;
    if (env.LIMITS) {
      const [userUsed, sharedUsed] = await Promise.all([
        env.LIMITS.get(userKey).then((v) => toInt(v, 0)),
        env.LIMITS.get(sharedKey).then((v) => toInt(v, 0)),
      ]);
      if (sharedUsed >= sharedLimit) {
        return json({ code: "SHARED_DAILY_LIMIT", message: "Today's free renders are used up.", resetAt }, 429);
      }
      if (!exempt.includes(uid) && userUsed >= userLimit) {
        return json({ code: "USER_DAILY_LIMIT", message: "You've used today's renders.", limit: userLimit, resetAt }, 429);
      }
    }

    // 4. Run the model (multipart, exactly as Cloudflare documents for FLUX.2 klein)
    const aiForm = new FormData();
    aiForm.append("prompt", prompt);
    aiForm.append("input_image_0", new Blob([bytes], { type: "image/png" }), "reference.png");
    aiForm.append("width", "768");
    aiForm.append("height", "768");
    const formResponse = new Response(aiForm);
    let result;
    try {
      result = await env.AI.run(MODEL, {
        multipart: { body: formResponse.body, contentType: formResponse.headers.get("content-type") },
      });
    } catch (e) {
      const msg = String((e && e.message) || e);
      if (/neuron|limit|quota|429|capacity exceeded/i.test(msg)) {
        return json({ code: "SHARED_DAILY_LIMIT", message: "Today's free renders are used up.", resetAt }, 429);
      }
      return json({ code: "RENDER_FAILED", message: "The render failed. Try again.", detail: msg.slice(0, 300) }, 502);
    }
    const imageB64 = result && (result.image || (result.result && result.result.image));
    if (!imageB64) {
      return json({ code: "RENDER_FAILED", message: "No image came back. Try again." }, 502);
    }

    // 5. Count only successful renders
    if (env.LIMITS) {
      const ttl = 60 * 60 * 48;
      const [userUsed, sharedUsed] = await Promise.all([
        env.LIMITS.get(userKey).then((v) => toInt(v, 0)),
        env.LIMITS.get(sharedKey).then((v) => toInt(v, 0)),
      ]);
      await Promise.all([
        env.LIMITS.put(userKey, String(userUsed + 1), { expirationTtl: ttl }),
        env.LIMITS.put(sharedKey, String(sharedUsed + 1), { expirationTtl: ttl }),
      ]);
    }
    return json({ image: imageB64, resetAt });
  },
};

// ---------- helpers ----------

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}

function toInt(v, fallback) {
  const n = parseInt(v, 10);
  return Number.isFinite(n) ? n : fallback;
}

function nextUtcMidnight() {
  const d = new Date();
  d.setUTCHours(24, 0, 0, 0);
  return d.toISOString();
}

// PNG: 8-byte signature, then IHDR with width/height as big-endian uint32 at bytes 16–23.
function pngSize(b) {
  const sig = [137, 80, 78, 71, 13, 10, 26, 10];
  if (b.length < 24 || sig.some((v, i) => b[i] !== v)) return null;
  const dv = new DataView(b.buffer, b.byteOffset, b.byteLength);
  return { width: dv.getUint32(16), height: dv.getUint32(20) };
}

function b64urlToBytes(s) {
  s = s.replace(/-/g, "+").replace(/_/g, "/");
  while (s.length % 4) s += "=";
  const bin = atob(s);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

async function getGoogleKeys() {
  const now = Date.now();
  if (jwksCache.keys && now < jwksCache.expires) return jwksCache.keys;
  const res = await fetch(JWKS_URL);
  if (!res.ok) throw new Error("Could not load Google signing keys");
  const data = await res.json();
  const maxAge = /max-age=(\d+)/.exec(res.headers.get("cache-control") || "");
  jwksCache = { keys: data.keys || [], expires: now + (maxAge ? parseInt(maxAge[1], 10) : 3600) * 1000 };
  return jwksCache.keys;
}

// Verifies a Firebase Auth ID token (RS256) for the given project and returns the user's uid.
export async function verifyFirebaseIdToken(token, projectId, nowSec = Math.floor(Date.now() / 1000)) {
  const parts = (token || "").split(".");
  if (parts.length !== 3) throw new Error("malformed token");
  const header = JSON.parse(new TextDecoder().decode(b64urlToBytes(parts[0])));
  const payload = JSON.parse(new TextDecoder().decode(b64urlToBytes(parts[1])));
  if (header.alg !== "RS256" || !header.kid) throw new Error("bad header");
  if (payload.aud !== projectId) throw new Error("wrong audience");
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) throw new Error("wrong issuer");
  if (!payload.sub || typeof payload.sub !== "string") throw new Error("no subject");
  if (typeof payload.exp !== "number" || payload.exp < nowSec - 60) throw new Error("expired");
  if (typeof payload.iat !== "number" || payload.iat > nowSec + 300) throw new Error("issued in the future");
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
  return payload.sub;
}
