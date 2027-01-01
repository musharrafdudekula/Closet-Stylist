<div align="center">

<img src="docs/images/banner.svg" alt="Closet Stylist" width="100%">

**A personal AI stylist for Android that builds outfits from the clothes you already own.**

[Download](https://github.com/musharrafdudekula/Closet-Stylist/releases/latest) · [Release notes](https://github.com/musharrafdudekula/Closet-Stylist/releases) · [Report a bug](https://github.com/musharrafdudekula/Closet-Stylist/issues)

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-DD2C00?style=for-the-badge&logo=firebase&logoColor=white)
![Gemini](https://img.shields.io/badge/Gemini-8E75B2?style=for-the-badge&logo=googlegemini&logoColor=white)
![Cloudflare Workers AI](https://img.shields.io/badge/Cloudflare%20Workers%20AI-F38020?style=for-the-badge&logo=cloudflare&logoColor=white)

![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Version](https://img.shields.io/github/v/release/musharrafdudekula/Closet-Stylist?style=flat-square&label=version)
![Cost](https://img.shields.io/badge/cost-free%20tiers%20only-success?style=flat-square)

</div>

## Table of Contents

- [Overview](#overview)
- [Screenshots](#screenshots)
- [Features](#features)
- [How It Works](#how-it-works)
- [Installation & Setup](#installation--setup)
- [Free Tier Limits](#free-tier-limits)
- [Tech Stack](#tech-stack)
- [Support the Project](#support-the-project)
- [Contributors](#contributors)
- [Special Thanks](#special-thanks)
- [Legal Disclaimer & Terms of Use](#legal-disclaimer--terms-of-use)

## Overview

Most of us own plenty of clothes but still stand in front of the wardrobe thinking "I have nothing to wear." Closet Stylist turns your real wardrobe into a digital closet. Photograph your clothes once, and the app cuts each piece out, tags it and renders a clean mannequin image. Then it puts together outfits for the occasion, the weather and your taste, using only what you own.

> [!IMPORTANT]
> Closet Stylist runs entirely on free tiers. AI requests come out of shared daily quotas, so every account has a daily limit. Limits reset at midnight Pacific time for Gemini and 00:00 UTC for Cloudflare.

## Screenshots

<img src="https://github.com/user-attachments/assets/1211c7f5-b68d-4410-b346-8d3584e7d07b" alt="Closet Stylist screens: Today, Wardrobe, Outfits, Item details, Talk to Momo and Profile" width="100%">

## Features

### What's New in v1.0.1

Tell the stylist about your body type, style and budget, and get outfits that follow the live weather. New buys suggest pieces that complete a look, and the nav island now plays scenes for every season and festivals like Pongal, Diwali and Eid. See the [release notes](https://github.com/musharrafdudekula/Closet-Stylist/releases/tag/v1.0.1) for everything in this version.

<details>
<summary><b>Wardrobe</b></summary>

- **Photo detection:** ML Kit finds each piece in a photo, and Gemini names it and tags its category, colour and pattern.
- **Mannequin images:** Each piece gets a clean ghost-mannequin image, rendered on Cloudflare Workers AI.
- **Add without photo:** Add a piece by hand with its name, category, colour and tags.
- **Category tabs:** All, Tops, Bottoms, Layers, Sets, Shoes and Accessories, each with a live count.
- **Filter and sort:** Filter by colour, pattern and wear history.
- **Multi-select:** Select several pieces and delete them together.
- **Wardrobe charts:** See your categories, colours and most-worn pieces in Profile.

</details>

<details>
<summary><b>Styling</b></summary>

- **Style me:** Pick an occasion and the weather to get a complete outfit with a reason for each piece.
- **Style profile:** A short, optional survey covers your fit, styles, colours, body type, face shape and budget.
- **Body and face detection:** Find your body type and face shape from a photo. It runs on your phone, and the photo is never uploaded or saved.
- **New buys:** Up to three pieces that complete the look, within your budget, with shopping links.
- **Live weather:** Outfits follow the forecast where you are, or for a trip up to 15 days ahead.
- **Style notes:** Write your rules once, like fits you prefer or colours to avoid, and the stylist follows them every time.
- **Create outfit:** Put together a look by hand from up to 12 pieces.
- **Looks and favorites:** Save outfits and star the ones you love. Favorites show on Today.

</details>

<details>
<summary><b>Momo</b></summary>

- **Voice stylist:** Talk to Momo, the cat mascot, and hear outfit ideas spoken back.
- **Voice input:** Dictate notes and searches with the mic button.

</details>

<details>
<summary><b>Notifications</b></summary>

- **Style nudges:** Witty reminders daily or 3 times a week, with optional AI-written messages. Pick a time, or let the app learn when you usually open it.
- **Trend alerts:** Occasional seasonal picks through Firebase Cloud Messaging.
- **Quiet hours:** No nudges between 10 PM and 7 AM.

</details>

<details>
<summary><b>Appearance</b></summary>

- **Floating island navigation:** A nav island and a glass top bar, edge to edge.
- **Seasonal scenes:** Pixel-art scenes for the season or a festival play on the nav island after 3 minutes without a touch, until you touch the screen.
- **Haptics:** Subtle touch feedback across the app. You can turn it off in Profile.

</details>

<details>
<summary><b>Account and limits</b></summary>

- **Sign in:** Email and password, or Google.
- **Email verification:** A free verification link from Firebase.
- **Fair daily limits:** Per-user daily AI limits, with automatic fallback to a lighter Gemini model.

</details>

## How It Works

```mermaid
flowchart LR
    A["Photo of your clothes"] --> B["Gemini finds and tags each piece"]
    B --> C["ML Kit cuts it out on the phone"]
    C --> D["Cloudflare Worker renders a mannequin image"]
    D --> E["Saved to your Firestore wardrobe"]
    E --> F["Gemini builds an outfit for the occasion"]
```

1. **Detect:** Gemini, through Firebase AI Logic, finds every garment in the photo and tags it.
2. **Cut out:** ML Kit Subject Segmentation isolates each piece on the phone.
3. **Render:** A Cloudflare Worker checks that you're signed in, applies daily limits and runs FLUX.2 [klein] on Workers AI.
4. **Store:** Pieces, looks and settings are saved to Cloud Firestore.
5. **Style:** Gemini builds outfits from your wardrobe, your style notes, the occasion and the weather.

No API keys live in the app. Both Workers trust only the signed-in user's Firebase ID token.

## Installation & Setup

### Android Installation

1. Download **Closet-Stylist.apk** from the [latest release](https://github.com/musharrafdudekula/Closet-Stylist/releases/latest).
2. Open it on your phone and allow installs from your browser if Android asks.

Requires Android 7.0 (API 24) or newer. If you installed an earlier build signed with a different key, uninstall it first.

<details>
<summary><b>Building from Source</b></summary>

#### Requirements

- Android Studio (latest stable), or just a GitHub account for the Actions build
- A free Firebase project and a free Cloudflare account

#### 1. Clone

```bash
git clone https://github.com/musharrafdudekula/Closet-Stylist.git
cd Closet-Stylist
```

#### 2. Set up Firebase

1. Create a Firebase project and add an Android app with your own package name.
2. Download `google-services.json` into `app/`. It is ignored by Git, so it never reaches the repo.
3. Turn on **Authentication** (Email/Password and Google), **Cloud Firestore** and **AI Logic**.
4. Publish `firestore.rules` in **Firestore Database → Security**, or run `firebase deploy --only firestore:rules`.
5. Add your signing key's SHA-1 under **Project settings → Your apps** so Google sign-in works.

#### 3. Deploy the Cloudflare Workers

| Worker | File | Bindings and variables |
|---|---|---|
| Mannequin renders | `worker/closet-render-worker.js` | Workers AI as `AI`, KV as `LIMITS`, `FIREBASE_PROJECT_ID` |
| Email codes (optional) | `worker/closet-otp-worker.js` | KV as `OTP_STORE`, `FIREBASE_PROJECT_ID`, `OTP_FROM_EMAIL`, secrets `RESEND_API_KEY` and `OTP_SECRET` |

Put each Worker's address in `WORKER_URL` in `RenderClient.kt` and `OtpClient.kt`. Email codes also need a domain verified in Resend. They are off by default, and the app uses Firebase's verification link. To turn them on, set `CODE_EMAILS_ENABLED = true` in `OtpClient.kt`.

#### 4. Build

- **Android Studio:** open the project and run the `app` configuration.
- **GitHub Actions:** add the repository secrets `GOOGLE_SERVICES_JSON` (the contents of `google-services.json`) and `DEBUG_KEYSTORE_BASE64` (your signing key in base64). Publishing a release builds the APK and attaches it automatically. You can also run **Actions → Build APK** by hand.

</details>

## Free Tier Limits

| Service | Free allowance |
|---|---|
| Firebase (Spark) | 1 GiB Firestore storage, 50k reads and 20k writes a day |
| Gemini | Daily free requests per project, shared by everyone using the app |
| Cloudflare Workers AI | 10,000 neurons a day, about 75–80 mannequin renders |
| Firebase Cloud Messaging | Free |
| Open-Meteo | Free for non-commercial use |

## Tech Stack

| Layer | Tools |
|---|---|
| App | Kotlin, Jetpack Compose, Material 3, WorkManager, DataStore |
| AI | Gemini through Firebase AI Logic, ML Kit Subject and Selfie Segmentation |
| Image renders | Cloudflare Workers AI with FLUX.2 [klein] 4B |
| Backend | Firebase Auth, Cloud Firestore, App Check, Cloud Messaging |
| Weather | Open-Meteo |
| CI | GitHub Actions builds and attaches the APK |
| Built with | Google AI Studio |

## Support the Project

If Closet Stylist is useful to you, give the repo a star, and [open an issue](https://github.com/musharrafdudekula/Closet-Stylist/issues) when something breaks or you have an idea.

## Contributors

- [@musharrafdudekula](https://github.com/musharrafdudekula): design, development, testing and releases.

## Special Thanks

Closet Stylist is built on these projects and services.

| Project | Used for |
|---|---|
| [Firebase](https://firebase.google.com) | Sign-in, database, notifications and Gemini access |
| [Gemini](https://ai.google.dev) | Detecting clothes and building outfits |
| [ML Kit](https://developers.google.com/ml-kit) | Cutting pieces out of photos on the phone |
| [Cloudflare Workers AI](https://developers.cloudflare.com/workers-ai/) | Mannequin image renders |
| [FLUX.2 klein](https://bfl.ai) by Black Forest Labs | The image model behind the renders |
| [Open-Meteo](https://open-meteo.com) | Free weather data |
| [Jetpack Compose](https://developer.android.com/compose) | The app's interface |
| [Google AI Studio](https://aistudio.google.com) | Building and testing the app |

## Legal Disclaimer & Terms of Use

1. **Personal project.** Closet Stylist is a personal, non-commercial project. It is not affiliated with or endorsed by Google, Firebase or Cloudflare.
2. **Your data.** Your wardrobe photos, looks and settings are stored in the Firebase project the app is connected to. Photos are sent to Gemini and Cloudflare Workers AI only to tag pieces and render images.
3. **AI suggestions.** Outfit ideas and tags are generated by AI and can be wrong. Use your own judgement.
4. **Provided as is.** The app is provided without warranty of any kind. Free-tier limits can change at any time.
5. **Licence.** This repository does not include a licence yet, so all rights are reserved by the author.
