<div align="center">

# 👗 Closet Stylist

**Your personal AI stylist, built from the clothes you already own.**

Snap your clothes, get clean mannequin-style wardrobe images, and let AI put together outfits for any occasion.

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-DD2C00?style=for-the-badge&logo=firebase&logoColor=white)
![Gemini](https://img.shields.io/badge/Gemini-8E75B2?style=for-the-badge&logo=googlegemini&logoColor=white)
![Cloudflare Workers](https://img.shields.io/badge/Cloudflare%20Workers%20AI-F38020?style=for-the-badge&logo=cloudflare&logoColor=white)

![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Cost](https://img.shields.io/badge/Cost-%E2%82%B90%20%C2%B7%20free%20tiers%20only-success?style=flat-square)
![Version](https://img.shields.io/badge/version-1.0-blue?style=flat-square)

</div>

---

## ✨ Why Closet Stylist?

Most of us own plenty of clothes but still stand in front of the wardrobe thinking *"I have nothing to wear."* Closet Stylist turns your real wardrobe into a digital closet and suggests outfits that actually fit the occasion, the weather and your taste.

## 🚀 Features

| | Feature | What it does |
|---|---|---|
| 📸 | **Auto-detect from photos** | Pick any photo from your gallery. Every clothing piece in it is detected, named, categorised and tagged with colour and pattern. |
| 🧍 | **Mannequin wardrobe** | Each piece is turned into a clean ghost-mannequin product image, so your closet looks like an online store. |
| 🪄 | **Style me** | Get a complete outfit for any occasion (office, date night, wedding, travel) from your own clothes. Don't like it? Tap *Try another*. |
| 📝 | **Style notes** | Tell the stylist your rules ("slim fits, earthy colours, no shorts at work"), and it follows them every time. |
| ❤️ | **Looks & favorites** | Save outfits, heart the ones you love and find them anytime. |
| 🗂️ | **Smart wardrobe** | Category tabs with live counts, a filter & sort sheet (colour, pattern, wear history) and multi-select delete. |
| 🐱 | **Momo** | A friendly cat mascot you can talk to with your voice. |
| 🔔 | **Witty nudges** | Sarcastic, relatable daily notifications based on your closet, the day and the weather, plus trend alerts. |
| ❄️ | **Holiday frost scenes** | Seasonal pixel-art scenes that play on the nav bar, different every time. |
| 🛡️ | **Fair-use limits** | Per-user daily AI limits and automatic fallback to a lighter model, so the free quota never runs dry. |

## 🧠 How it works

```mermaid
flowchart LR
    A["📷 Gallery photo"] --> B["Gemini<br/>detects each piece"]
    B --> C["ML Kit<br/>on-device cutout"]
    C --> D["Cloudflare Worker<br/>FLUX.2 [klein]"]
    D --> E[("Firestore<br/>your wardrobe")]
    E --> F["Gemini stylist<br/>+ your style notes"]
    F --> G["👕 Outfit for the occasion"]
```

1. **Detect:** Gemini (through Firebase AI Logic) finds every garment in the photo and tags it.
2. **Cut out:** ML Kit Subject Segmentation isolates the piece on the phone.
3. **Render:** A small Cloudflare Worker checks that you're signed in, applies daily limits and runs FLUX.2 [klein] on Workers AI to make the mannequin image.
4. **Store:** Pieces, looks and settings are saved to your own Firestore database.
5. **Style:** Gemini builds outfits from your wardrobe, your style notes and the occasion.

## 🛠️ Tech stack

| Layer | Tools |
|---|---|
| App | Kotlin, Jetpack Compose, Material 3, WorkManager, DataStore |
| AI | Gemini via Firebase AI Logic (with model fallback), ML Kit Subject & Selfie Segmentation |
| Image renders | Cloudflare Workers AI: `@cf/black-forest-labs/flux-2-klein-4b` |
| Backend | Firebase Auth (Google sign-in), Cloud Firestore, App Check, Cloud Messaging |
| Weather | Open-Meteo (free, no API key) |
| Built with | Google AI Studio |

## 💸 Runs entirely on free tiers

| Service | Free allowance |
|---|---|
| Firebase (Starter) | 1 GiB Firestore storage, 50k reads and 40k writes a day |
| Gemini | Daily free requests per project, shared by all users of the app |
| Cloudflare Workers AI | 10,000 neurons a day (about 75–80 mannequin renders) |
| Firebase Cloud Messaging | Free |
| Open-Meteo | Free for personal use |

> Gemini limits reset at midnight Pacific time, and Cloudflare limits reset at 00:00 UTC.

## 📦 Getting started

### Requirements
- Android Studio (latest stable)
- An Android phone or emulator running Android 7.0 (API 24) or newer
- A free Firebase project and a free Cloudflare account

### 1. Clone
```bash
git clone https://github.com/musharrafdudekula/Closet-Stylist.git
cd Closet-Stylist
```

### 2. Set up Firebase
1. Create a Firebase project and add an Android app with your own package name.
2. Download `google-services.json` and put it in `app/` (replace the existing one).
3. Turn on **Authentication → Google**, **Cloud Firestore** and **AI Logic (Gemini Developer API)**.
4. Deploy the security rules: `firebase deploy --only firestore:rules`
5. *(Optional)* Create the document `config/limits` with `{ "styleDaily": 15, "tagDaily": 30, "exemptUids": [] }`.

### 3. Deploy the render Worker
1. In Cloudflare, go to **Workers & Pages → Create → Hello World** and name the Worker `closet-render`.
2. Paste in the code from [`worker/closet-render-worker.js`](worker/closet-render-worker.js) and click **Deploy**.
3. Under **Settings → Bindings**, add **Workers AI** as `AI` and, optionally, a **KV namespace** as `LIMITS`.
4. Under **Settings → Variables**, add `FIREBASE_PROJECT_ID` (plus `USER_DAILY_LIMIT` and `SHARED_DAILY_LIMIT` if you want them).
5. Open `https://closet-render.<your-subdomain>.workers.dev/health` to check that it's running.

> No Cloudflare API token is needed. The Worker uses the built-in AI binding, so no secret ever goes into the app.

### 4. Point the app at your Worker
In `app/src/main/java/com/example/data/RenderClient.kt`, set:
```kotlin
const val WORKER_URL = "https://closet-render.<your-subdomain>.workers.dev"
```

### 5. Build and run
Open the project in Android Studio and click **Run ▶**.

## 🗂️ Project structure

```
app/src/main/java/com/example/
├── data/            # Gemini service, Firestore repository, cutouts, mannequin renders
├── frost/           # Holiday frost scenes (director, sprites, overlay)
├── notifications/   # Daily nudges, phrase bank, FCM trend alerts, weather
├── ui/
│   ├── components/  # Floating island nav, glass top bar, sheets, Momo
│   ├── screens/     # Today, Wardrobe, Looks, Profile, Item detail, Auth
│   └── theme/       # Colours, typography
├── ClosetViewModel.kt
└── MainActivity.kt
worker/
└── closet-render-worker.js   # Cloudflare Worker for mannequin renders
```

## 🔒 Privacy

Your photos and wardrobe live in **your own** Firebase project. Mannequin renders go through your own Cloudflare Worker, which only accepts requests from users signed in to your Firebase project. Nothing is sold or shared.

---

<div align="center">

Made with ❤️ in Chennai by [Musharraf Dudekula](https://github.com/musharrafdudekula)

⭐ If you like the idea, star the repo!

</div>
