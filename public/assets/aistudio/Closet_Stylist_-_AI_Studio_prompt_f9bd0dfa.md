# Build "Closet Stylist", a pixel-exact clone

Build a mobile-first Progressive Web App called **Closet Stylist**. It is a personal AI stylist. I photograph my clothes, AI tags each piece, and I pick an occasion (and, optionally, the weather). AI then suggests complete outfits made **only from clothes I own**. I can save looks I like.

The app must look and behave like a native iPhone app, not a website. Follow every value below exactly: sizes, spacing, radii, colours, copy, animation timings and behaviour. Nothing is optional unless it says so.

---

## 0. Tech stack

- React + TypeScript + Tailwind CSS (v4-style 4px spacing scale). Use `lucide-react` for icons, `framer-motion` for animation, `vaul` for bottom sheets and `sonner` for toasts.
- Backend: **Supabase** (free tier) for email/password auth, Postgres and private photo storage. Read `SUPABASE_URL` and `SUPABASE_ANON_KEY` from environment variables. If they are missing, show a one-screen setup notice.
- AI: **Gemini** via `@google/genai`, using the API key AI Studio provides. Use the current fast Gemini Flash model with JSON output (`responseMimeType: "application/json"` plus `responseSchema`).
- Client-side routing with these paths: `/` (Today), `/wardrobe`, `/looks`, `/profile`, `/auth`, `/reset-password`. Use the query params `?piece=<uuid>` on Today, `?cat=<category>` on Wardrobe and `?occasion=<occasion>` on Looks. Filter changes use `replace` navigation.
- Every px value below is a CSS pixel. "safe-top" = `env(safe-area-inset-top)` and "safe-bottom" = `env(safe-area-inset-bottom)`. Viewport meta: `width=device-width, initial-scale=1, viewport-fit=cover`.

---

## 1. Supabase setup (run this SQL)

```sql
CREATE TABLE public.profiles (
  user_id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  style_notes text NOT NULL DEFAULT '',
  nickname text NOT NULL DEFAULT '' CHECK (char_length(nickname) <= 30),
  avatar_style smallint NOT NULL DEFAULT 0 CHECK (avatar_style BETWEEN 0 AND 11),
  avatar_path text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE public.items (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL DEFAULT auth.uid(),
  photo_path text,
  name text NOT NULL,
  category text NOT NULL CHECK (category IN ('Top','Bottom','Layer','One-piece / set','Shoes','Accessory')),
  colour text NOT NULL DEFAULT '',
  tags text[] NOT NULL DEFAULT '{}',
  is_sample boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX items_user_created_idx ON public.items (user_id, created_at DESC);
CREATE TABLE public.looks (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL DEFAULT auth.uid(),
  title text NOT NULL,
  occasion text NOT NULL,
  weather text NOT NULL,            -- '' when no weather was picked
  item_ids uuid[] NOT NULL DEFAULT '{}',
  why text NOT NULL DEFAULT '',
  tip text NOT NULL DEFAULT '',
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX looks_user_created_idx ON public.looks (user_id, created_at DESC);

-- Row level security: each user sees and edits only their own rows (select/insert/update/delete).
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.looks ENABLE ROW LEVEL SECURITY;
CREATE POLICY "own profile" ON public.profiles FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "own items"   ON public.items    FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "own looks"   ON public.looks    FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());

-- Profile row created on sign-up, with the nickname from sign-up metadata and a pseudo-random avatar style 0-11.
CREATE OR REPLACE FUNCTION public.handle_new_user() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  INSERT INTO public.profiles (user_id, nickname, avatar_style)
  VALUES (NEW.id,
          left(btrim(regexp_replace(coalesce(NEW.raw_user_meta_data ->> 'nickname', ''), '\s+', ' ', 'g')), 30),
          mod(abs(hashtext(NEW.id::text)::bigint), 12)::smallint)
  ON CONFLICT (user_id) DO NOTHING;
  RETURN NEW;
EXCEPTION WHEN OTHERS THEN RETURN NEW;
END; $$;
CREATE TRIGGER on_auth_user_created_profile AFTER INSERT ON auth.users FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- Private storage bucket "clothing"; files live under "<user_id>/..."
INSERT INTO storage.buckets (id, name, public) VALUES ('clothing', 'clothing', false) ON CONFLICT DO NOTHING;
CREATE POLICY "own photos" ON storage.objects FOR ALL TO authenticated
  USING (bucket_id = 'clothing' AND (storage.foldername(name))[1] = auth.uid()::text)
  WITH CHECK (bucket_id = 'clothing' AND (storage.foldername(name))[1] = auth.uid()::text);

-- Lets the signed-in user delete their own account from the client.
CREATE OR REPLACE FUNCTION public.delete_my_account() RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  DELETE FROM public.looks WHERE user_id = auth.uid();
  DELETE FROM public.items WHERE user_id = auth.uid();
  DELETE FROM auth.users WHERE id = auth.uid();
END; $$;
REVOKE EXECUTE ON FUNCTION public.delete_my_account() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated;
```

Photos are read through **signed URLs** that are valid for 24 hours. Sign them in one batch per set of paths and cache them in memory, so images never reload. Re-sign a URL when it is within 60 s of expiring.

---

## 2. Design system

### 2.1 Colour tokens (CSS variables; dark mode follows the phone's system setting via `prefers-color-scheme`, with no in-app toggle)

| Token | Light | Dark |
|---|---|---|
| `--background` | `oklch(0.98 0.004 15)` ≈ #FBF7F7 | `oklch(0.16 0.002 15)` ≈ #0E0D0D |
| `--foreground` | `oklch(0.2 0.02 270)` ≈ #12161F | `oklch(0.97 0.003 15)` ≈ #F7F4F4 |
| `--card` (also popover) | `oklch(1 0 0)` #FFFFFF | `oklch(0.225 0.004 15)` ≈ #1E1B1B |
| `--card-foreground` | same as foreground | same as foreground |
| `--primary` | `oklch(0.568 0.215 16)` ≈ #D81B49 (raspberry red) | `oklch(0.68 0.215 15)` ≈ #FF4F6D |
| `--primary-foreground` | `oklch(0.99 0 0)` ≈ #FCFCFC | `oklch(0.16 0.01 15)` ≈ #110C0C |
| `--coral` / `--coral-foreground` | same as primary / primary-foreground | same as primary / primary-foreground |
| `--secondary` and `--muted` | `oklch(0.934 0.01 87.5)` ≈ #ECE9E2 | `oklch(0.28 0.005 15)` ≈ #2B2828 |
| `--secondary-foreground` | `oklch(0.25 0.02 270)` ≈ #1E212B | `oklch(0.96 0.006 90)` ≈ #F3F2ED |
| `--muted-foreground` | `oklch(0.5 0.02 270)` ≈ #5F636F | `oklch(0.74 0.006 15)` ≈ #AEA9A9 |
| `--accent` | `oklch(0.95 0.025 15)` ≈ #FFE8E9 | `oklch(0.29 0.048 15)` ≈ #402124 |
| `--accent-foreground` | `oklch(0.43 0.17 16)` ≈ #97032E | `oklch(0.88 0.055 15)` ≈ #FAC9CC |
| `--surface` | `oklch(0.985 0.004 88)` ≈ #FBFAF7 | `oklch(0.2 0.003 15)` ≈ #171516 |
| `--destructive` | `oklch(0.56 0.22 27)` ≈ #D8151E | `oklch(0.66 0.2 24)` ≈ #F45152 |
| `--destructive-foreground` | `oklch(0.985 0.005 90)` ≈ #FBFAF6 | `oklch(0.99 0.003 90)` ≈ #FCFCF9 |
| `--border` | `oklch(0.9 0.01 87)` ≈ #E1DED7 | `oklch(1 0 0 / 10%)` |
| `--input` (input border) | `oklch(0.88 0.012 87)` ≈ #DBD7CF | `oklch(1 0 0 / 16%)` |
| `--ring` | primary | primary |
| `--scrim` (sheet overlay) | `oklch(0.15 0.02 270 / 45%)` | `oklch(0 0 0 / 60%)` |
| `--mascot-fur` | `oklch(0.84 0.07 60)` ≈ #EDC09D | `oklch(0.88 0.05 70)` ≈ #EDD2B5 |
| `--mascot-fur-light` | `oklch(0.95 0.03 75)` ≈ #FBECD9 | `oklch(0.96 0.02 80)` ≈ #F9F1E3 |
| `--mascot-ink` | `oklch(0.27 0.03 40)` ≈ #33211B | same |
| `--mascot-pink` | `oklch(0.78 0.11 15)` ≈ #F59AA1 | same |

Every border uses `--border` by default. Set `color-scheme: light dark` on `:root`.

### 2.2 Shadows

- `shadow-soft`: light `0 1px 2px oklch(0.2 0.02 270 / 4%), 0 8px 24px -12px oklch(0.2 0.02 270 / 14%)`; dark `0 1px 2px oklch(0 0 0 / 30%), 0 10px 28px -14px oklch(0 0 0 / 70%)`.
- `shadow-float`: light `0 10px 30px -10px oklch(0.568 0.215 16 / 30%)` (a red glow); dark `0 10px 30px -10px oklch(0 0 0 / 70%)`.

### 2.3 Radius scale (base 16px). These are custom values; use them exactly.

`sm` 12px · `md` 14px · `lg` 16px · `xl` 20px · `2xl` 24px · `3xl` 28px · `4xl` 32px · `full` 9999px. Below, "r24" means 24px, and so on.

### 2.4 Typography

- One font stack for everything (display and body): `-apple-system, BlinkMacSystemFont, "SF Pro Text", "SF Pro Display", system-ui, "Segoe UI", sans-serif`. Do not load any web font.
- `-webkit-font-smoothing: antialiased`. Weights: regular 400, medium 500, semibold 600.
- Leading: `tight` 1.25, `snug` 1.375, `relaxed` 1.625, `none` 1. Tracking `tight` = -0.025em.
- Every `input`, `textarea` and `select` is 16px, so iOS never zooms on focus.

### 2.5 Global CSS behaviour

- `* { -webkit-tap-highlight-color: transparent }`; `html { -webkit-text-size-adjust: 100%; overscroll-behavior-y: none }`; `body { touch-action: manipulation; background: var(--background); color: var(--foreground) }`.
- `.pressable`: `transition: transform 140ms ease, opacity 140ms ease, background-color 140ms ease; user-select: none`, and `:active { transform: scale(0.97) }`.
- `.no-scrollbar`: hides scrollbars (`scrollbar-width: none` plus `::-webkit-scrollbar { display: none }`).
- `.shimmer`: `position: relative; overflow: hidden; background: var(--muted)`. Its `::after` covers it fully with `linear-gradient(90deg, transparent, color-mix(in oklab, var(--card) 70%, transparent), transparent)` and animates `translateX(-100%) → translateX(100%)` over 1.4s ease-in-out, infinitely.
- Under `prefers-reduced-motion: reduce`, disable the shimmer animation and the pressable scale. Wrap the app in framer-motion `<MotionConfig reducedMotion="user">`.
- Tab bar height variable `--tabbar-h: 64px`.

### 2.6 Base form controls

- **Input**: full width, 1px border `--input`, padding 4px 12px, `shadow-sm`, transparent background, placeholder in muted-foreground. Focus: no outline, `ring 1px var(--ring)`. Disabled: opacity .5. Every usage overrides this to **height 48px (or 52px where stated), r24, background card (or background where stated), 16px text**.
- **Textarea**: same styling, padding 8px 12px.
- **Label**: 14px, medium, leading 1.
- **PasswordInput**: an Input with 48px right padding plus a 48px-wide full-height button at the right edge. The button has radius 24, colour muted-foreground, and a 20px `Eye`/`EyeOff` icon. Its aria-label is "Show password"/"Hide password" with `aria-pressed`, and it toggles type password/text.

---

## 3. App shell (signed-in area)

- Root container: `max-width: 480px`, centred, `min-height: 100dvh`, background `--background`. All fixed elements (tab bar, CTA, sheets) are also capped at 480px and centred.
- **Auth guard**: if there is no session, redirect to `/auth`. When offline, use the last remembered `{id, email}` from localStorage instead (see §10).
- **Page transition**: on every route change the `<main>` re-mounts with `initial {opacity:0, y:14, scale:0.985}` → `animate {opacity:1, y:0, scale:1}`, spring stiffness 320, damping 28.
- **Offline banner**: shown when `navigator.onLine` is false. It is sticky at top, z-index 50, background accent, padding 12px 20px, centred 14px text in accent-foreground: `Offline · Browsing saved copies. Styling and changes need internet.`

### 3.1 Bottom tab bar

- `<nav aria-label="Main">`: fixed to the bottom, full width (max 480, centred), z-index 40. It has a top border, background `card` at 90% opacity with `backdrop-filter: blur(24px)`, and bottom padding = safe-bottom.
- Inner grid: 5 equal columns, height 64px, items centred.
- Columns: **Today** (MascotGlyph cat icon, `/`) · **Wardrobe** (`Shirt`, `/wardrobe`) · **centre Add button** · **Looks** (`Heart`, `/looks`) · **Profile** (`UserRound`, `/profile`).
- Tab item: a full-height flex column, centred, gap 2px, min-height 44px, 200ms colour transition. The icon is 24px and the label is 11px. Active tabs are primary; inactive tabs are muted-foreground.
  - Active marker: a 28px × 3px bar, primary, bottom corners rounded, sitting at the very top of the tab. It slides between tabs with a shared framer `layoutId` (spring 480/32).
  - When a tab becomes active, its icon bounces: `y [0,-6,0]`, `scale [1,1.18,1]`, 0.4s easeOut.
- **Add button**: a 60px circle with `margin-top: -28px`, so it rises above the bar. Background primary, `Plus` icon 28px with stroke 2 in primary-foreground. It has `shadow-float` and a 4px ring in the background colour. aria-label "Add clothes". On tap it scales to 0.88 and rotates 90° (spring 480/16), then opens the **Add sheet** (§7.1). The Add sheet can be opened from any screen.

### 3.2 Screen component (used by Today, Wardrobe, Looks and Profile)

- Bottom padding: `calc(64px + safe-bottom + 40px)`.
- **Sticky compact bar**: sticky top, z-index 30, top padding safe-top, 1px bottom border, 200ms colour transition. Inside it is a 44px-high row with 20px horizontal padding and a centred title (16px, medium).
  - Collapsed state (`window.scrollY > 48`): background `--background` at 85% with `backdrop-filter: blur(24px)`, border `--border`, and the compact title at opacity 1 / translateY 0.
  - Expanded state: transparent border and background; the compact title is at opacity 0 / translateY 4px. All transitions run 200ms.
  - Optional action slot: absolutely placed 12px from the right, 44px high.
- **Large header** (below the bar): padding 0 20px 12px. An optional eyebrow sits above the title (14px, medium, muted-foreground). The title is an `h1` at 34px, semibold, leading 1.25, tracking -0.025em. The whole header fades to opacity 0 (200ms) when collapsed.

### 3.3 Chip (filter pill)

A pressable button 44px high with padding 0 16px, rounded-full, a 1px border, 14px medium text, gap 6px and no shrinking. It uses `aria-pressed`. Active: border, background and text use primary / primary-foreground. Inactive: border `--border`, background card, foreground text.

### 3.4 Bottom sheet (vaul Drawer)

- Overlay: fixed full-screen with background `--scrim` and z-index 50. Do **not** scale the page behind it.
- Panel: fixed to the bottom, full width (max 480, centred), z-index 50, `max-height: 94dvh`, flex column. Top corners r28, a 1px border with no bottom border, background `--background`, `shadow-float`, no outline.
- Grab handle: 40px × 6px, rounded-full, muted-foreground at 30%, centred, 12px from the top.
- Header: padding 16px 20px 8px, left-aligned, gap 6px. The title is 20px medium. The description is 14px muted-foreground; when there is no description, the title text is used as a screen-reader-only description.
- Body: scrolls vertically with `overscroll-behavior: contain`, padding 0 20px and bottom padding `calc(safe-bottom + 20px)`.
- Swipe down or tap the scrim to dismiss, unless the sheet is marked non-dismissible.

### 3.5 Toasts (sonner)

Position top-centre, offset top `calc(safe-top + 12px)`, theme follows the system. Each toast has background `--background`, text foreground, border `--border` and `shadow-lg`. Use success, error and plain variants exactly as noted throughout.

### 3.6 Shared stylist state (kept at shell level, so it survives tab switches)

`occasion` (default `"Office"`), `weather` (default `null`), `notes` (""), `outfits[]`, `worthAdding | null`, `meta {occasion, weather}` of the last full request, `saved` (a map of outfitKey → look id), `savingKey`, `loading` (full request running) and `regeneratingIndex` (a single-card request). `outfitKey(ids)` = the ids sorted and joined with `"|"`.

---

## 4. Momo, the cat mascot

Momo is a small cat in a red scarf, and it is the stylist's character. Its name constant is `MASCOT_NAME = "Momo"`. Moods: `idle | thinking | happy | sleepy | shy`. Reproduce this SVG exactly with framer-motion (`FUR=var(--mascot-fur)`, `LIGHT=var(--mascot-fur-light)`, `INK=var(--mascot-ink)`, `PINK=var(--mascot-pink)`; scarf fill = `var(--primary)`).

`viewBox="0 0 120 124"`, `width = height = size`, `role="img"`, `aria-label="Momo the cat, {waiting|thinking|delighted|dozing|covering its eyes}"` (by mood), `overflow: visible`, no shrinking.

Whole-body animation (`animate` on the svg; "loop" = repeat infinitely, easeInOut):
- idle: `y [0,-3,0]`, loop 3.2s
- thinking: `rotate [-5,5,-5]`, loop 1.8s
- happy: `y [0,-12,0,-5,0]`, loop 0.9s, repeatDelay 1.3s, easeOut
- sleepy: `y [0,2,0]`, loop 4.2s
- shy: still (0.2s transition)

Layers, in order:
1. Shadow: `<ellipse cx=60 cy=118 rx=26 ry=4 fill=INK opacity=.12/>`
2. Tail: `<path d="M82 104 C102 104 106 86 97 77" fill=none stroke=FUR stroke-width=9 stroke-linecap=round/>`, origin (0,1). It rotates `[-8,14,-8]` (0 when sleepy) on a loop of 0.6s when happy and 2.2s otherwise.
3. Body `<ellipse cx=60 cy=98 rx=25 ry=19 fill=FUR/>` and belly `<ellipse cx=60 cy=102 rx=14 ry=12 fill=LIGHT/>`.
4. Head group (origin 0.5,1). When idle it tilts `rotate [0,0,-4,0,0]` over a 5s loop with times `[0,.7,.8,.9,1]`. It contains:
   - Ears: `M30 46 L27 16 Q27 12 31 14 L54 29 Z` and `M90 46 L93 16 Q93 12 89 14 L66 29 Z` (FUR); inner ears `M34 37 L33 22 L45 30 Z` and `M86 37 L87 22 L75 30 Z` (PINK)
   - Head `<ellipse cx=60 cy=57 rx=35 ry=29 fill=FUR/>`; cheeks `<ellipse cx=37 cy=67 rx=6 ry=3.5/>` and `<ellipse cx=83 cy=67 rx=6 ry=3.5/>` in PINK at opacity .6
   - Eyes, when the mood is idle, thinking or shy (open eyes): a group that moves to `x:2, y:-3` when thinking. Inside it is a blink group that animates `scaleY [1,1,0.1,1]` on a 3.6s loop with times `[0,.92,.96,1]`. The blink group holds two pupils, `circle (47,57) r4.6` and `(73,57) r4.6` in INK, plus highlights `(48.6,55.4) r1.5` and `(74.6,55.4) r1.5` in LIGHT.
   - Otherwise the eyes are closed lines (stroke INK, width 3, round caps). Happy: `M42 59 Q47 51 52 59` and `M68 59 Q73 51 78 59` (smiling arcs). Sleepy: `M42 57 Q47 61 52 57` and `M68 57 Q73 61 78 57`.
   - Nose `M57.5 63 h5 l-2.5 3 Z` (INK); mouth `M54 68 Q57 71 60 68 Q63 71 66 68` (stroke INK 1.8, round, no fill)
5. Scarf `M36 79 Q60 92 84 79 L86 87 Q60 101 34 87 Z` (primary). Scarf tail `M68 90 L79 105 L70 108 L63 93 Z` (primary, opacity .82, origin 0,0) swings `rotate [-4,6,-4]` on a 2.6s loop.
6. Paws: `ellipse (49,114) rx8 ry5.5` and `(71,114)` in LIGHT. When shy they spring up over the eyes to `x:-2,y:-57` and `x:2,y:-57` (spring 380/22).
7. Thinking extras: three FUR dots, `(95,26) r2.6`, `(103,18) r3.8` and `(113,8) r5.4`. Each pulses `opacity [.25,1,.25]` and `scale [.8,1.1,.8]` on a 1.2s loop, delayed i×0.18s.
8. Happy extras: two primary hearts, path `M{x} {y} c-2 -4 -8 -2 -6 3 c1 3 6 6 6 6 c0 0 5 -3 6 -6 c2 -5 -4 -7 -6 -3 Z` at (12,30) and (100,24). They float `y [4,-12]` with `opacity [0,1,0]` on a 1.6s loop, easeOut, delayed 0s and 0.5s.
9. Sleepy extra: the text "z" at (94,30), fontSize 15, colour muted-foreground. It floats `y [0,-8]` with `opacity [0,.8,0]` on a 2.4s loop, easeOut.

**MascotGlyph** (a one-colour cat face used as an icon; `stroke=currentColor`, no fill, stroke-width 1.8, round caps and joins, `viewBox 0 0 24 24`):
`<path d="M5 9.2 4.4 3.6 9 6.3q3-.9 6 0l4.6-2.7L19 9.2q2 2.1 2 4.8c0 4.3-4 7-9 7s-9-2.7-9-7q0-2.7 2-4.8Z"/>`, `<path d="M9 13.2v.6M15 13.2v.6" stroke-width="2.2"/>`, `<path d="M10.4 16.6q.8.8 1.6 0 .8.8 1.6 0" stroke-width="1.5"/>`.

**MascotSays** (the mascot with a speech bubble): a row with padding 0 20px, `align-items: flex-end`, gap 10px.
- Left: a button with aria-label "Say hi to Momo", margin-bottom -4px, min-height 44px, r28, and a focus ring of 2px ring colour. It holds the Mascot at size 84. On tap it does `scale .86, rotate -10` (spring 420/12) and calls `onTap`.
- Right: the bubble, with `role="status" aria-live="polite"`, flex 1, margin-bottom 12px, radius 28px except the bottom-left corner at 16px, background card, padding 12px 16px and `shadow-soft`. The line is 15px with leading 1.375, in foreground colour. It animates between lines with AnimatePresence mode "wait": `opacity 0, y 6 → 1, 0 → exit opacity 0, y -6`, 0.18s. Optional children render under the line.

---

## 5. Item visuals and collage

**ItemVisual(item, showName = true)**
- If the item has a photo and its signed URL is ready: `<img>` with object-fit cover, full size, `loading=lazy`, and alt = item name.
- If it has a photo but the URL isn't ready yet: a full-size `.shimmer`.
- If it has no photo: a full-size flex column, centred, gap 6px, padding 8px, background card. It shows a circle swatch (aspect 1, width 42%, max-width 80px, 1px border, shadow-soft, background `swatchFor(colour || name)`). Under it, when `showName` is true, the name appears in 11px medium, leading 1.25, centred, clamped to 2 lines.

**Collage(items, showNames = true)**: a flat-lay square.
- Sort by category order: Top, One-piece / set, Bottom, Layer, Shoes, Accessory.
- "Main" = Top, One-piece / set and Bottom; "side" = everything else. If there are no main items, the side items become main.
- Container: `aspect-ratio 1`, flex row, gap 6px, r28, background muted, padding 6px. The left column is `flex: 3`, a column with gap 6. The right column (only if side items exist) is `flex: 2`, a column with gap 6. Each tile is `flex: 1`, min-height 0, overflow hidden, r24, background card, and holds an ItemVisual.
- With no items at all: a square, r28, background muted, with a centred 32px `Shirt` icon in muted-foreground.

**CollageSkeleton**: the same container. The left column has 2 shimmer tiles and the right column has 3, all r24.

---

## 6. Screens

### 6.1 Today (`/`), the stylist

Screen title "Today". The eyebrow is the greeting: before 12:00 "Good morning", before 17:00 "Good afternoon", otherwise "Good evening". With a nickname it becomes "Good morning, {nickname}". The content is a vertical stack with gap 28px and bottom padding 96px.

1. **MascotSays**. Mood: `thinking` while loading, `happy` when results exist, `sleepy` when the wardrobe is empty, otherwise `idle`. The line:
   - while loading, it rotates every 1.6s through "Checking your colours…", "Matching the occasion…", "Finding your best pieces…", "Balancing the fits…". The rotation is disabled under reduced motion, which shows the first message only.
   - with results: `Ta-da! {One look | N looks} for {occasion lowercased}. Swipe through them.`
   - with an empty wardrobe: `Your closet is empty, so I've nothing to style yet. Add a few pieces?`, followed by a "Go to wardrobe" link (44px high, 15px, primary, margin-left -4px, margin-top 4px, padding 0 4px).
   - with a required piece: `Building everything around your {piece name lowercased}.`
   - otherwise: `{Occasion} it is{, and {weather lowercased} out}. Tap Style me when you're ready.`
   - Tapping Momo cycles a "boop" line through "Mrrp!", "That tickles.", "I'm on it, promise.", "Nice scarf, right?" and "Purr.". The boop clears as soon as the occasion, weather, loading state or result count changes.
2. **Required-piece banner** (only when `?piece=` matches an item): wrapper with padding 0 20px. Inner row: flex, gap 12px, r24, background accent, text accent-foreground, padding 6px 6px 6px 16px. The text is 14px, truncated: "Styling around {name}". At the end is a 44px round X button (`X` icon 18px, aria-label "Stop styling around this piece") that clears the param.
3. **Occasion picker**: an `h2` with padding 0 20px, 13px, muted-foreground: "What's the occasion?". The row below it has margin-top 10px, horizontal scroll, hidden scrollbar, `scroll-snap-type: x proximity`, scroll-padding 20px, padding 4px 20px, gap 8px and `overscroll-behavior-x: contain`.
   - Each card is a button 104px wide and 96px high, non-shrinking, snap-centre, r22, 1px border, padding 12px, a flex column with space-between, text left-aligned, with a 200ms colour transition. It uses `aria-pressed`.
   - Inactive: border `--border`, background card, foreground text. Active: transparent border, primary-foreground text, and a primary pill behind the content (absolute fill, r22, `shadow-float`). The pill slides between cards with a framer `layoutId` (spring 420/30).
   - Contents: an icon at 22px with stroke 1.6, then the label at 14px, leading 1.25. When a card becomes active its icon wiggles `rotate [0,-16,12,0]`, `scale [1,1.25,1]` over 0.45s.
   - Entrance: cards stagger in from `opacity 0, y 14` with delay i × 0.035s (spring 380/26). Tap scales to 0.94.
   - Occasions and icons: Office `Briefcase` · Casual day out `Coffee` · Date night `Wine` · Party `PartyPopper` · Wedding / festive `Gem` · Family function `Users` · Interview `Handshake` · Travel `Plane` · Gym `Dumbbell`.
   - Whenever the selection changes, scroll **only this row** horizontally to centre the selected card (smooth, or instant under reduced motion). Never scroll the page.
4. **Weather picker** (optional; default none): an `h2` "And the weather? (optional)" styled like the occasion heading. The row below it has margin-top 10px, padding 0 20px and horizontal scroll. Inside it is an inline-flex segmented control: gap 4px, rounded-full, background muted, padding 4px.
   - Each segment is a pressable 44px high with padding 0 14px, rounded-full, 14px text, gap 6px and no wrapping. Inactive: muted-foreground. Active: foreground text with a sliding thumb behind it (background card, shadow-soft, rounded-full, `layoutId`, spring 420/30); the icon turns primary.
   - The icon is 16px with stroke 1.7. Tapping the active segment deselects it, back to no weather. Options: Hot & humid `Flame` · Warm `Sun` · Mild `CloudSun` · Cool `Wind` · Rainy `CloudRain`. Re-centre this row on change, like the occasion row.
5. **Details**: padding 0 20px.
   - Collapsed: a button "+ Add details" (`Plus` 16px, gap 6px, 44px high, 15px, primary, margin-left -4px, padding 0 4px).
   - Expanded (it starts expanded if notes already exist): it animates from `opacity 0, height 0` to auto. A label (13px, muted) reads "Anything else I should know?". Below it, with margin-top 8px, is an Input 48px high, r24, card background, 16px, maxLength 300, placeholder `Client lunch, lots of walking, no jeans…`. It autofocuses when the notes are empty.
6. **Results anchor** (`scroll-margin-top: 64px`). Tapping Style me scrolls it smoothly into view.
   - **Loading**: padding 0 20px, then a card at r28 with background card, padding 12px and shadow-soft. It holds a CollageSkeleton, then a shimmer bar (16px high, 58.3% wide, rounded-full, margin 16px 4px 0), then another shimmer bar (16px high, 83.3% wide, margin 10px 4px 8px).
   - **Results carousel**: a horizontal scroller with `scroll-snap-type: x mandatory` and a hidden scrollbar. Each slide is an `<article>` at 100% width, non-shrinking, snap-centre, with padding 0 20px 12px.
     - The slide's card enters from `opacity 0, y 28, scale .94, rotate -1.5° (even index) / +1.5° (odd index)` (spring 260/22, delay i × 0.07s). The card is r28 with background card, padding 12px and shadow-soft.
     - The collage is a pressable full-width button (aria-label "See details for {title}") that opens the **Outfit sheet**. While this card is regenerating, show a CollageSkeleton instead.
     - Text block (padding 16px 8px 0):
       - A row aligned to the baseline with space-between and gap 12px: the title `h3` at 21px medium, leading 1.25, tracking tight, plus a counter "1 of 3" at 13px, tabular numbers, muted.
       - "Why" with margin-top 8px, 15px, relaxed leading, muted.
       - Tip with margin-top 12px, padding-top 12px and a 1px top border; a flex row with gap 10px, 15px, relaxed leading. It has a `Lightbulb` icon at 18px, stroke 1.7, primary, margin-top 2px.
     - Actions (margin-top 16px): a 2-column grid with gap 8px.
       - **Save button**: 48px high, rounded-full, 15px, gap 8px, `aria-pressed`. Unsaved: background muted, foreground text, an outline `Heart` (18px) in coral, label "Save". Saved: background coral, coral-foreground text, a filled heart, label "Saved". On each state change the heart pops from scale 0.5 to 1 (spring 520/11).
       - On saving, a burst of 5 filled coral hearts (14px each) shoots out from the button centre. For n = -2…2, each animates from `opacity 1, x 0, y 0, scale .5` to `opacity 0, x n·20, y -38 - (|n| % 2)·16, scale 1.15` over 0.75s, easeOut.
       - Tapping a saved outfit again un-saves it: delete the look and show the toast "Removed from Looks". Saving shows the success toast "Saved to Looks". Disable the button while its save is running. On error: "Couldn't update your saved looks. Please try again."
       - **Try another**: 48px high, rounded-full, background muted, 15px, gap 8px, `RefreshCw` at 18px with stroke 1.7 (it spins while this card regenerates). Disabled (opacity .6) while any regeneration is running. It replaces only that card with one new outfit.
   - **Worth adding** (last slide, if present): the article is 100% wide with padding 0 20px. The box has min-height 288px, a flex column centred vertically, r28, a 1px dashed border in primary at 50%, background accent at 50% and padding 24px.
     - A 48px circle (background card, primary icon, shadow-soft) holds a `ShoppingBag` icon at 22px, stroke 1.6.
     - Then, with margin-top 20px, 13px muted text: "One piece worth adding".
     - Then, with margin-top 4px, an `h3` at 24px medium, leading 1.25, tracking tight: {name}.
     - Then, with margin-top 12px, 15px relaxed muted text: {reason}.
   - **Dots** (only when there are 2 or more slides): margin-top 8px, centred. Each dot is a 28 × 28px button (aria-label "Go to card N", `aria-current`) holding an 8px-high pill. Active: 20px wide, primary. Inactive: 8px wide, muted-foreground at 30%. 200ms transition. The active index = `round(scrollLeft / clientWidth)`; tapping a dot scrolls smoothly. Reset to the first slide when a new set arrives.
7. **Style me CTA**: render it through a portal into `body`. It is fixed with `bottom: calc(64px + safe-bottom + 12px)`, full width (max 480, centred), padding 0 20px, z-index 30 and `pointer-events: none` on the wrapper.
   - The button is 56px high, full width, rounded-full, background coral, coral-foreground text, 17px medium, gap 10px and `shadow-float`. Tap scales to 0.96 (spring 500/18).
   - Content: MascotGlyph at 22px plus "Style me" (or "Style me again" once results exist).
   - While loading it is disabled and shows "Styling" followed by 3 dots (6px circles in the current colour, gap 4px). The dots bounce `y [0,-5,0]` over 0.7s, repeating, delayed i × 0.12s.
   - Styling also requires the current `?piece=` item when one is set.

### 6.2 Wardrobe (`/wardrobe`)

Title "Wardrobe". The eyebrow is "{n} pieces" (or "1 piece").

- **Loading**: a 3-column grid with gap 10px and padding 8px 20px 0, holding 9 shimmer squares at r24 (`role=status`, aria-label "Loading wardrobe").
- **Error**: padding 24px 20px 0, muted text: "Your wardrobe couldn't be loaded. Pull down to refresh or try again shortly."
- **Empty**: a centred column with padding 40px 32px 0.
  - Mascot `sleepy` at size 132.
  - `h2` with margin-top 24px, 24px medium: "Start your closet".
  - With margin-top 8px, 15px muted text: "Photograph your clothes and Momo labels each one. Then get outfits made only from what you own."
  - A button with margin-top 24px: 56px high, full width, rounded-full, coral, 16px medium, shadow-soft, "Add your first piece". It opens the Add sheet.
  - A button with margin-top 10px: 56px high, full width, rounded-full, background card, primary text, 16px medium, shadow-soft, "Try a sample wardrobe" ("Adding…" while busy, opacity .6). It inserts the 12 sample items (§9) with `is_sample = true`. Success toast "Sample wardrobe added"; error "Couldn't add the sample wardrobe. Please try again."
- **With items**:
  - **Search** (padding 0 20px): a search input 48px high, full width, r24, a transparent 1px border (ring colour on focus), background muted, 16px text, padding-left 44px and padding-right 44px, with the native cancel button hidden. Placeholder and aria-label: "Search your wardrobe". A `Search` icon (18px, muted) sits 16px from the left, vertically centred. When the field has text, a 44px clear button (`X` 18px, muted, aria-label "Clear search") sits 2px from the top-right. The search matches name, colour, category or any tag (case-insensitive).
  - **Category chips**: margin-top 12px, a horizontally scrolling row with a hidden scrollbar, gap 8px and padding 0 20px 4px. The chips are "All {total}" followed by each category with its count: "Top {n}", "Bottom {n}" and so on (all 6, even when the count is 0). The count is at 70% opacity. They drive `?cat=`.
  - **Sample banner** (when sample items exist): margin 12px 20px 0, a flex row with gap 12px, r24, background accent, text accent-foreground, padding 6px 6px 6px 16px. The text reads "{n} sample item(s) in your wardrobe" at 14px medium. At the end is a button 44px high, rounded-full, background card, foreground text, padding 0 16px, 14px medium: "Remove sample items". It deletes all items where `is_sample` is true, with the toast "Sample items removed".
  - **Grid**: margin-top 16px, 3 columns, gap 10px, padding 0 20px. Each item animates in from `opacity 0, scale .86, y 10` (spring 380/24, delay `min(i,14) × 0.025s`). Each item is a pressable square button (aspect 1, r24, background card, shadow-soft, overflow hidden, aria-label = name) holding an ItemVisual. Tapping it opens the **Item sheet** (§7.2).
  - **No matches**: padding 40px 20px 0, centred muted text: "Nothing matches. Try another filter or search."

### 6.3 Looks (`/looks`)

Title "Looks". The eyebrow is "{n} saved".

- **Loading**: a 2-column grid with gap 12px and padding 8px 20px 0, holding 4 shimmer cards at aspect 4/5, r28.
- **Error**: "Your looks couldn't be loaded. Please try again shortly."
- **Empty**: a centred column with padding 56px 32px 0. Mascot `happy` at size 124. An `h2` with margin-top 24px, 24px medium: "No saved looks yet". Then, with margin-top 8px, 15px muted text: "Tap the heart on an outfit you like and it lands here." Then a link-button with margin-top 24px (56px high, full width, rounded-full, coral, 16px medium): "Style me", which goes to Today.
- **With looks**:
  - Occasion chips (only when the saved looks use more than one occasion): "All" plus each occasion in use, in the canonical order. They drive `?occasion=`, in a row with padding 0 20px 4px and gap 8px.
  - Grid: margin-top 12px, 2 columns, gap 12px, padding 0 20px. Each card animates in from `opacity 0, scale .9, y 12` (spring 340/24).
  - Card: a pressable button, r28, background card, padding 8px, shadow-soft, `touch-action: pan-y`, no text selection, `-webkit-touch-callout: none`. It contains a Collage (no names, r24), the title (margin-top 8px, padding 0 4px, 14px medium, truncated) and the occasion (padding 0 4px 4px, 12px muted, truncated).
  - **Tap** opens the Outfit sheet. **Press and hold for 500ms** opens the delete confirmation; the click that follows is swallowed and the context menu is suppressed.
  - Footer hint: margin-top 20px, centred 12px muted text: "Press and hold a look to delete it."
- **Outfit sheet** (opened from Looks): its footer has a "Delete look" button (48px high, full width, rounded-full, 15px medium, destructive text, `Trash2` 18px).
- **Delete-look sheet**: title "Delete this look?", description `"{title}" will be removed from your saved looks.`. Body: a 2-column grid with gap 10px and padding-top 12px. "Keep it" is 52px high, rounded-full, background muted, 15px medium. "Delete" is 52px high, destructive background and foreground, disabled while busy (opacity .6). Toast "Look deleted"; error "Couldn't delete this look. Please try again." Deleting closes both sheets.

### 6.4 Profile (`/profile`)

Title "Profile" (no eyebrow). The content is a vertical stack with gap 20px and padding 0 20px. Each section is a card: r28, background card, padding 20px, shadow-soft.

1. **Profile card**
   - A grid with columns `auto 1fr`, gap 16px, items centred. Left: an Avatar at 72px. Right: the nickname (20px medium, truncated, or "Add a nickname" when empty) and the email below it (14px muted, truncated).
   - A button with margin-top 16px: 48px high, full width, rounded-full, accent, 15px medium, gap 8px, `Pencil` 16px, "Edit profile". It opens the Edit profile sheet.
   - While loading: a shimmer at 128px high, r24.
2. **Style notes**
   - A label (18px medium): "Style notes". With margin-top 4px, 14px muted: "The stylist follows these every time."
   - A textarea with margin-top 12px: min-height 112px, r24, background `--background`, 16px, maxLength 600, placeholder "slim fits, earthy colours, no shorts at work".
   - "Save notes", with margin-top 12px: 48px high, full width, rounded-full, primary, 15px medium. It is disabled (opacity .4) until the text differs from the saved value. Saving upserts the profile and toasts "Style notes saved"; error "Couldn't save your style notes. Please try again."
   - While loading: a shimmer at 112px.
3. **Wardrobe stats**
   - A header row (space-between, aligned to baseline) with the `h2` "Wardrobe" (18px medium) and "{n} pieces · {m} looks" (14px muted).
   - A list with margin-top 16px and 12px between rows, covering all 6 categories. Each row has the category name and its count (count muted) on one line at 14px medium, space-between. Under it, with margin-top 6px, is an 8px-high rounded-full track in muted, filled with a primary bar of width `count / maxCount × 100%` (500ms width transition).
   - If sample items exist, a button with margin-top 20px: 48px high, full width, rounded-full, muted, 15px medium, "Remove {n} sample item(s)".
   - While loading: a shimmer at 160px.
4. **Account** (card with overflow hidden and no padding)
   - An `h2` with padding 20px 20px 0, 18px medium: "Account".
   - A list with margin-top 8px and dividers between rows. Each row is 56px high, padding 0 20px, gap 12px, 15px medium: a 20px muted icon, the label (flex 1) and a 20px muted `ChevronRight`. Rows: "Change email" (`Mail`) and "Change password" (`KeyRound`).
5. **Sign out**: 56px high, full width, rounded-full, background card, 16px medium, destructive text, shadow-soft, `LogOut` 20px, gap 8px. Signing out clears every cache and offline copy, signs out locally and goes to `/auth`.
6. **Delete account**: 48px high, full width, rounded-full, 15px medium, destructive text, `Trash2` 18px. It opens the Delete account sheet.

**Avatar**: a circle (default 64px; overflow hidden) with `background: linear-gradient(135deg, oklch(0.76 0.15 H), oklch(0.5 0.19 H+35))` and a white icon at 46% of its size, stroke 2.2. If there is a photo, the photo fills it instead (object-fit cover). There are 12 styles, indexed 0–11, each with a hue H, an icon and a label: 15 `Shirt` "Red shirt" · 45 `Crown` "Orange crown" · 80 `Star` "Gold star" · 140 `Flower2` "Green flower" · 175 `Glasses` "Teal glasses" · 210 `Gem` "Sky gem" · 250 `Watch` "Blue watch" · 285 `Sparkles` "Violet sparkles" · 320 `Heart` "Pink heart" · 350 `Scissors` "Rose scissors" · 110 `Footprints` "Lime footprints" · 30 `Palette` "Amber palette". An out-of-range index falls back to 0.

### 6.5 Sign in (`/auth`) and reset password (`/reset-password`)

**AuthFrame**: `<main>` with max-width 480px, centred, `min-height: 100dvh`, a flex column centred vertically, background `--background`, and padding 0 24px. Top padding is `calc(safe-top + 32px)` and bottom padding is `calc(safe-bottom + 32px)`.
- Mascot at size 104 with margin-left -8px.
- `h1` with margin-top 16px: 34px semibold, leading 1.25, tracking tight.
- Subtitle with margin-top 8px: 16px muted.
- The content follows with margin-top 32px.
- If a session already exists, go to `/`.

Form: fields stacked with 16px between them; each field stacks its label and input with 6px between. Inputs are 52px high, r24, card background, 16px. The submit button is 56px high, full width, rounded-full, coral, 16px medium, shadow-soft, disabled while busy (opacity .6), and reads "One moment…" while busy.

Modes:
- **signin**: title "Closet Stylist", subtitle "Sign in to open your wardrobe.", fields Email and Password, CTA "Sign in".
- **signup**: title "Create your closet", subtitle "One account keeps your wardrobe on every device.". It adds a first field, "What should we call you?" (placeholder "A nickname (optional)", max 30), sent as user metadata `nickname`. CTA "Create account". If sign-up returns a session, go to `/`; otherwise show the "Check your email" state with kind confirm.
- **forgot**: title "Reset password", subtitle "Enter your email and we'll send you a reset link.", Email only, CTA "Send reset link". It sends a reset email that redirects to `/reset-password`.

The password needs at least 6 characters. Mascot mood: `shy` while the password field is focused (the paws cover the eyes), `thinking` while busy, `idle` otherwise.

Below the form: a centred column with margin-top 16px.
- In signin mode only: "Forgot password?" (44px high, padding 0 12px, 14px medium, muted).
- Then the mode switch (44px high, padding 0 12px, 15px medium, primary): "New here? Create an account" or "Already have an account? Sign in".

Errors show as error toasts with the auth message, or "Something went wrong. Please try again." by default.

**Check your email** state (mascot `happy`), title "Check your email":
- Subtitle: "We sent a confirmation link to {email}. Open it to finish creating your account." (or, for a reset, "We sent a password reset link to {email}.").
- A box with r28, background accent, padding 16px, gap 12px, accent-foreground text, holding a `MailCheck` icon at 24px and "It can take a minute to arrive. Check your spam folder too." (14px medium).
- A button with margin-top 24px: 56px high, rounded-full, primary, 16px medium, "Back to sign in".

**Reset password**:
- While the recovery session is being checked, the button is disabled.
- If the link is invalid, show title "Link expired", subtitle "This reset link is no longer valid. Ask for a new one from the sign-in screen.", and a primary 56px button "Back to sign in".
- Otherwise show title "New password", subtitle "Choose a new password for your account.", and the field "New password" (min 6). The coral button reads "Save password" ("Saving…" while busy). On success, toast "Password updated" and go to `/`.

---

## 7. Sheets

### 7.1 Add sheet (opened by the centre + button)

- Title "Add to wardrobe", description "Snap a photo and Momo fills in the details."
- While reviewing cards: title "Confirm the details", description "Check the details, then save each piece.". The sheet then **cannot be swiped away**.

Hidden inputs:
- Camera: `accept="image/*" capture="environment"`.
- Gallery: `accept="image/*" multiple`.

Reset each input's value after use, and ignore files that aren't images.

**Source list**: 10px between rows, padding-top 8px. Each row is a pressable button: min-height 64px, full width, flex, gap 16px, r28, background card, padding 12px, shadow-soft, text left-aligned. Each holds an icon box (48px, r24) with a 20px icon, the label (16px medium) and a hint below it (14px muted).
- "Take photo" / "Use your camera": `Camera`, icon box in **primary** background with primary-foreground.
- "Choose from gallery" / "Pick one or many": `Images`, icon box in accent.
- "Add without photo" / "Just type the details": `PencilLine`, icon box in accent. It adds a blank, ready card.

**Per-photo pipeline** (at most 3 photos in parallel):
1. Resize to a JPEG with the long side at most 1000px, quality 0.82. Paint a white background first and respect EXIF orientation (`createImageBitmap(file, {imageOrientation: "from-image"})`, falling back to `<img>`). Progress 10% → 35%.
2. Upload to `clothing/{userId}/{uuid}.jpg` with contentType image/jpeg and cacheControl 31536000. Progress → 100%, then the status becomes "reading". If the card was discarded meanwhile, delete the upload.
3. **At the same time**, send the JPEG as base64 to Gemini for tagging (§8.1). On success, pre-fill the form. On failure, set the note to "{error} Fill in the details yourself.".
4. Status → ready. An upload failure shows the toast "Couldn't upload {file name | that photo}. Please try again." and removes the card.

**Review card**: r28, background card, padding 16px, shadow-soft. Cards are stacked with 16px between them and padding-top 8px.
- Top row: flex, centred, gap 12px.
  - A 64px thumbnail (r24, background muted, image cover). Blank cards show a 20px `PencilLine` icon instead, centred and muted.
  - The status area (flex 1):
    - *uploading*: "Uploading…" (14px medium), then a progress bar with margin-top 8px (6px high, rounded-full, background muted, primary fill, `role=progressbar`, aria-label "Upload progress", 500ms width transition).
    - *reading*: a MascotGlyph (18px, pulsing) plus "Momo is taking a look…" (14px medium, primary), then a shimmer bar with margin-top 8px (6px high, rounded-full).
    - *ready/saving*: "Looks right?" if it has a photo and no note, otherwise "Describe this piece" (14px medium). Any note shows below it with margin-top 2px at 12px muted.
  - A 44px round discard button (background muted, muted icon `X` 18px, aria-label "Discard this piece"). It also deletes the uploaded photo.
- When ready, below it with margin-top 16px and 16px between elements: the **ItemForm** (§7.3), then "Add to wardrobe" (48px high, full width, rounded-full, primary, 15px medium, `Check` 18px, gap 8px; "Saving…" while saving, opacity .6).
- Below all the cards:
  - A 2-column grid with gap 10px: "Close" (48px, rounded-full, muted, 15px medium) and "Add more photos" (48px, rounded-full, accent, 15px medium; opens the gallery).
  - If 2 or more cards are ready: "Add all {N} pieces" (52px, full width, rounded-full, coral, 15px medium).
- Saving validates that the name isn't empty ("Give this piece a name first."). It inserts the item, removes the card and toasts "Added to your wardrobe" (or "{N} pieces added to your wardrobe"). Error: "Couldn't save this piece. Please try again." When the last card is saved, close the sheet.
- Closing with unsaved cards deletes their uploaded photos, frees the preview URLs and toasts "{N} unsaved piece(s) discarded".

### 7.2 Item sheet ("Edit piece")

The body stacks its contents with 20px between them and padding-top 4px:
1. The photo: centred, aspect 4/5, full width with max 288px, r28, background muted, shadow-soft, holding an ItemVisual.
2. "Style around this piece": 52px high, full width, rounded-full, accent, 15px medium, gap 8px, MascotGlyph 20px. It closes the sheet and navigates to `/?piece={id}`.
3. ItemForm, pre-filled.
4. "Save changes": 52px, full width, rounded-full, primary, 15px medium. Empty name → toast "Give this piece a name."; success → "Saved" and close; error → "Couldn't save your changes. Please try again."
5. Delete:
   - By default: "Delete piece", 48px, full width, rounded-full, destructive text, `Trash2` 18px, gap 8px.
   - Tapping it swaps in a confirmation box: r24, 1px border in destructive at 30%, background destructive at 10%, padding 16px. The text reads `Delete "{name}" from your wardrobe?` (14px medium). With margin-top 12px, a 2-column grid with gap 8px holds "Keep it" (44px, rounded-full, card, 14px medium) and "Yes, delete" (44px, rounded-full, destructive).
   - Deleting also removes the photo from storage. Toast "Removed from your wardrobe"; error "Couldn't delete this piece. Please try again."

### 7.3 ItemForm

Fields are stacked with 16px between them; each field stacks its label and control with 6px between.
- **Name**: Input 48px, r24, card, maxLength 60, placeholder "Navy slim-fit chinos".
- **Category**: a labelled button group, flex-wrap with gap 8px, one button per category. Each is pressable, 44px high, rounded-full, 1px border, padding 0 16px, 14px medium, styled like a Chip.
- A grid with columns `2fr 3fr` and gap 12px:
  - **Colour**: max 30, placeholder "Navy".
  - **Tags**: max 120, placeholder "smart casual, cotton, slim fit". Tags are comma-separated text.

On save:
- The name is trimmed and limited to its first 5 words.
- The colour is trimmed.
- Tags are split on commas, trimmed, lowercased, de-duplicated and capped at 8.

### 7.4 Outfit sheet

- Title = outfit title. Description = "{occasion} · {weather}" (or the occasion alone when there is no weather).
- The body stacks with 20px between elements and padding-top 4px:
  - A full-width Collage.
  - "Why" at 15px, relaxed leading, in foreground colour.
  - A tip box: flex, gap 12px, r24, background accent, padding 16px, accent-foreground. It holds a `Lightbulb` at 20px and the tip at 14px medium, relaxed leading.
  - "Pieces": an `h3` (14px medium, muted, margin-bottom 8px), then a list with 8px between rows. Each row is a flex row with gap 12px, r24, background card, padding 8px and shadow-soft. It holds a 56px thumbnail (r20, background muted, ItemVisual without the name), the name (15px medium, truncated) and "{category} · {colour}" (14px muted, truncated).
  - If some pieces were deleted, a line with margin-top 8px at 14px muted: "{n} piece is / pieces are no longer in your wardrobe."
  - Then the optional footer.

### 7.5 Profile sheets

All of these use 52px fields (r24, background `--background`) and a primary submit (52px, full width, rounded-full, 15px medium, disabled opacity .5).

- **Edit profile**: a form with 20px between elements and padding-top 4px.
  - A centred 96px avatar preview with shadow-soft.
  - A centred, wrapping row of buttons with gap 8px. Each is 44px high, rounded-full, padding 0 16px, 14px medium, gap 8px, with a 16px icon:
    - "Suggest another" (`Shuffle`, accent) picks a different random style and clears the photo.
    - "Use a photo" (`Camera`, muted) resizes the picked image to 512px JPEG.
    - "Remove photo" (`Trash2`, muted) only appears when there is a photo.
  - The fieldset "Pick an avatar" (legend 14px medium). With margin-top 8px, a 6-column grid with gap 8px holds the 12 avatars. Each is a round button (aspect 1, min-height 44px, padding 2px, 2px ring, transparent when not selected). The selected one has a primary ring plus a 20px primary check badge at bottom-right (-2px offset) with a `Check` icon at 12px, stroke 3. Picking an avatar clears the photo.
  - "Nickname" (max 30, placeholder "What should we call you?"), with the helper "The app and your stylist will call you this." (14px muted).
  - Submit "Save profile" ("Saving…").
  - On save: upload a new photo to `{userId}/avatar-{timestamp}.jpg`, upsert the profile (nickname cleaned), delete the old photo if it was replaced, toast "Profile updated", and close. Errors: "Couldn't upload your photo. Please try again." and "Couldn't save your profile. Please try again."
  - Nickname cleaning: replace control characters with spaces, collapse whitespace, trim, cut to 30 characters and trim again.
- **Change email**: description "You sign in with {email}. We'll send a confirmation link to the new address.". The field is "New email" (type email). The button reads "Send confirmation link" ("Sending…"). Entering the same address toasts "That's already your email."; success toasts "Confirmation link sent to {email}. Your email changes once you open it.".
- **Change password**: fields "Current password" and "New password" (min 6, helper "At least 6 characters."). The button reads "Change password" ("Saving…"). If the new password equals the current one, toast "Choose a password you haven't been using.". Verify the current password by re-signing in, then update. Success toast: "Password changed".
- **Delete account**: description "This permanently removes your wardrobe, photos, saved looks and profile. It can't be undone.". The field is labelled "Type DELETE to confirm" (autocapitalize characters).
  - A 2-column grid with gap 8px holds "Keep account" (52px, muted) and "Delete forever" (52px, destructive; disabled at opacity .4 until the field equals DELETE; "Deleting…" while running).
  - The flow: remove every file under `{userId}/` in storage, call `delete_my_account()`, clear the caches, sign out, toast "Your account was deleted", then go to `/auth`. Error: "We couldn't delete your account. Please try again."
  - The sheet can't be dismissed while busy.

---

## 8. AI (Gemini, JSON output)

### 8.1 Photo tagging

Send the image as inline base64 JPEG (low detail) with the text "Tag this clothing item.". System instruction:

> You catalogue clothing for a personal wardrobe app. Look at the photo of ONE clothing item and describe it. name: at most 5 words, colour first (e.g. 'Navy slim-fit chinos'). category: Top (shirts, tees, kurtas worn alone as a top), Bottom, Layer (jackets, blazers, sweaters, shrugs), One-piece / set (dresses, jumpsuits, suits, kurta sets, sarees, co-ords), Shoes, Accessory (belts, watches, bags, jewellery, scarves, caps). tags: 2-5 lowercase tags covering formality, pattern, fabric and fit.

Schema: `{ name: string (max 5 words), category: enum of the 6 categories, colour: string (main colour, 1–2 words), tags: string[] (2–5) }`, all required. Post-processing:
- name: limited to 5 words, falling back to "New piece".
- category: must be a known category, otherwise "Top".
- colour: trimmed.
- tags: trimmed, lowercased, de-duplicated, max 5.

### 8.2 Outfit generation

Inputs: occasion, weather (or null), notes (≤500 characters), `count` (3, or 1 for "Try another"), an optional required item id, and `avoid` (the item-id lists of the outfits currently on screen, max 12). Load the user's items (newest first, max 400), their profile (style notes and nickname), and their 8 most recent saved looks (title and item ids).

Pre-checks:
- If the wardrobe has neither (Top AND Bottom) nor a One-piece / set, return: "Add at least a top and a bottom (or a one-piece) to your wardrobe so I can build an outfit."
- If the required item isn't found: "That piece is no longer in your wardrobe."

Give each item a **short id** `i1, i2, …` in list order and map back afterwards. The user prompt consists of these lines, joined with blank lines and skipping empty ones:

```
Occasion: {occasion}
Weather: {weather}   — or, if none: "Weather: not specified. Do not assume a climate or apply weather restrictions; focus on the occasion and style notes."
My name: {nickname}
Extra details for today: {notes}
My style notes (always respect these): {style notes}
Required piece: {iN} ({name}) must be in EVERY outfit.
Do not repeat these recent combinations:
{saved look title}: i3, i7, i9      (one line per recent look, then one line per avoid list)
Wardrobe (id | name | category | colour | tags):
i1 | White oxford shirt | Top | White | smart casual, solid, cotton, regular fit
…   (use "-" for an empty colour or tags)
Suggest up to {count} outfit(s).
```

System instruction (add the bracketed part only when the user owns shoes):

> You are a personal stylist. Build outfits using ONLY the wardrobe items listed, referenced by their ids. Never invent ids. Every outfit must be complete: a Top and a Bottom, or a One-piece / set[, and always exactly one pair of Shoes]. Add a Layer or Accessories only when they suit the occasion and weather. Every outfit must fit the occasion's dress code (e.g. Interview and Office are polished, Gym is activewear, Wedding / festive is dressy or ethnic) and, only when provided, the weather (light, breathable fabrics and no heavy layers when hot or humid; layers when cool; avoid suede, white trousers and delicate shoes in rain). Do not assume weather when none is provided. Return the full number of outfits requested whenever the wardrobe allows; return fewer only when another suitable complete outfit truly cannot be made. Make the outfits clearly different from each other. When the wearer gives their name, address them by exactly that name once in each outfit's why; otherwise use no name. title: 3-6 words. why: exactly 2 sentences. tip: one practical styling tip (tuck, roll sleeves, layering order, etc.). worth_adding: one piece the wardrobe lacks that would unlock more outfits for this kind of occasion.

Schema: `{ outfits: [{ title (3–6 words), item_ids: string[], why (exactly 2 sentences), tip (one practical tip) }], worth_adding: { name (one piece not in the wardrobe), reason (one sentence) } }`, all required.

**Validation** (drop any outfit that fails):
- Map the short ids back to real ids, de-duplicate them and drop unknown ids.
- Each outfit must have (Top AND Bottom) OR a One-piece / set.
- If the user owns any Shoes, it must include Shoes.
- It must include the required item when one is set.
- No two outfits may have the same sorted-id key.
- Trim the text fields and keep at most `count` outfits.

If none survive: "I couldn't put together a complete outfit for that from your wardrobe. Try another occasion or add more pieces." `worthAdding` is null when its name is empty.

Error messages:
- Quota or billing: "AI credits have run out. Add credits to your workspace, then try again."
- Rate limit: "The stylist is busy right now. Give it a moment and try again."
- Other: "The stylist couldn't finish that. Please try again."
- Network failure on Style me: "The stylist couldn't be reached. Check your connection and try again."
- Offline: block the request.
- When the wardrobe can't be read: "I couldn't open your wardrobe. Please try again."

All errors show as error toasts.

"Try another" on card i: request `count: 1` using the **occasion and weather of the last full request**, with `avoid` = all the current outfits. Replace only that card. A full Style me request updates `meta`, `outfits` and `worthAdding`.

Saving a look stores `title`, `occasion` and `weather` (from meta; '' if none), plus `item_ids`, `why` and `tip`.

---

## 9. Data constants

- **Categories**: Top, Bottom, Layer, One-piece / set, Shoes, Accessory.
- **Occasions**: Office, Casual day out, Date night, Party, Wedding / festive, Family function, Interview, Travel, Gym.
- **Weathers**: Hot & humid, Warm, Mild, Cool, Rainy.
- **Sample wardrobe** (name | category | colour | tags):
  - White oxford shirt | Top | White | smart casual, solid, cotton, regular fit
  - Light blue linen shirt | Top | Light blue | smart casual, solid, linen, relaxed fit
  - Black crew-neck tee | Top | Black | casual, solid, cotton, regular fit
  - Maroon cotton kurta | One-piece / set | Maroon | festive, solid, cotton, straight fit
  - Dark indigo jeans | Bottom | Dark indigo | casual, solid, denim, slim fit
  - Navy slim chinos | Bottom | Navy | smart casual, solid, cotton twill, slim fit
  - Beige linen trousers | Bottom | Beige | smart casual, solid, linen, relaxed fit
  - Light denim jacket | Layer | Light blue | casual, solid, denim, regular fit
  - White sneakers | Shoes | White | casual, solid, leather, low-top
  - Brown loafers | Shoes | Brown | smart, solid, leather, slip-on
  - Tan leather belt | Accessory | Tan | smart casual, solid, leather
  - Steel strap watch | Accessory | Steel | smart, metal, classic
- **Swatch colours** for items without a photo: lowercase the colour (or the name), then take the **first** key in this order that the text contains. The fallback is `#B9B4AA`.
  light blue #A9C7E8 · sky #A9C7E8 · indigo #27325C · navy #1E2A4A · denim #5B7BA6 · cobalt #2340D6 · blue #3B63C4 · teal #1F7A7A · turquoise #3BB8B0 · off-white #F1EDE4 · off white #F1EDE4 · ivory #F3EEDD · cream #F1E8D2 · white #FAFAF7 · charcoal #3A3D42 · black #17181B · steel #A9AEB5 · silver #BFC3C8 · grey #8C9097 · gray #8C9097 · maroon #6E1F2B · burgundy #6B1A2C · wine #6B1A2C · coral #FF6A4D · rust #A8492B · red #C5302F · pink #EFA3B4 · peach #F6BFA0 · orange #E9822F · mustard #D1A12C · gold #C9A24A · yellow #EDCB4A · beige #DCCDB2 · khaki #B8A77E · tan #B98A5E · camel #BE9462 · brown #6B4630 · olive #6D7242 · sage #A9B79A · mint #B5DFC8 · green #3F7D4E · lavender #BCAEE0 · lilac #C4B2E0 · purple #6A459C · violet #6A459C

---

## 10. PWA, offline and meta

- **Manifest**:
  - `name` "Closet Stylist", `short_name` "Closet", `description` "Your wardrobe, styled by AI. Outfits from the clothes you already own."
  - `id`, `start_url` and `scope` are all "/". `display` "standalone", `orientation` "portrait", `background_color` and `theme_color` both `#0E0D0D`.
  - Icons: 192px and 512px PNG (purpose any), plus 512px (purpose maskable).
- **Head**:
  - `<meta name="theme-color" content="#FBF7F7" media="(prefers-color-scheme: light)">` and `content="#0E0D0D"` for dark.
  - `mobile-web-app-capable` and `apple-mobile-web-app-capable` set to yes, `apple-mobile-web-app-title` "Closet Stylist", status bar style "default".
  - Favicon and apple-touch-icon.
- **Page titles**:
  - "Today · Closet Stylist", "Wardrobe · Closet Stylist", "Looks · Closet Stylist", "Profile · Closet Stylist", "Sign in · Closet Stylist", "Set a new password · Closet Stylist" (noindex). The default is "Closet Stylist".
- **App icon** (generate it as an SVG and render the PNGs from it): a square with a vertical gradient from `#F72F4D` (top) to `#DA143A` (bottom). It holds a centred white clothes hanger drawn with thick rounded strokes: a hook curling up at the top and a wide triangular hanger body. A small pink dot (`#FDC4D0`) sits just to the upper-right of the hook.
- **Offline**:
  - Remember `{id, email}` in localStorage after sign-in.
  - After every successful load, save a snapshot of items, looks and profile to localStorage under `closet-offline-v1:{userId}:{kind}` as `{version:1, data}`. When offline (or on a network error other than 401/403), read from the snapshot. If there is no snapshot: "Open this screen online first to save an offline copy."
  - Cache item photos in the Cache API (`closet-offline-v1:photos:{userId}`) and serve them as blob URLs.
  - Register a service worker that pre-caches `/`, `/wardrobe`, `/looks` and `/profile`, but not inside an iframe or the dev preview.
  - Clear everything on sign-out and account deletion.
- **404 page**: centred. "404" at 72px medium, "Page not found" at 20px medium with margin-top 16px, "The page you're looking for doesn't exist or has been moved." at 14px muted with margin-top 8px, and a "Go home" button (rounded-full, primary, padding 12px 20px, 14px medium).
- **Error page**: centred. "This page didn't load" (20px medium, tight tracking), "Something went wrong on our end. You can try refreshing or head back home." (14px muted), then a "Try again" button (primary) and a "Go home" button (outlined), both rounded-full with padding 12px 20px.

---

## 11. Behaviour and accessibility checklist

- Every tap target is at least 44px. Icon-only buttons have an aria-label. Toggles use `aria-pressed`.
- The large title collapses into the compact blurred bar after scrolling past 48px.
- Horizontal rows (occasions, weather, chips, carousel) scroll on their own, never the page, and hide their scrollbars.
- No browser-style header or footer, and no hover-only UI.
- All motion respects reduced motion, and the loading copy stops rotating under it.
- Data refetches after every change. Photo URLs are signed once and reused, so images never flicker.
- Copy, colours, sizes and spacing must match this document exactly.
