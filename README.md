# Shree Ganesh Sangeet Yantra (Sangeet Yantra)

Modern Nepali Media Player for Web & Android — live Nepali FM radio streaming, live TV channels, automatic device music & video playback, radio alarms, sleep timer, stream recording, 5-band equalizer, YouTube playlists, and interactive Android home screen widgets.

## Project Structure

- `marketing-showcase.html` — Official showcase & APK download landing page (served at `/` on Vercel via `vercel.json`).
- `index.html` — Standalone responsive Web App / PWA (served at `/index.html` or `/app`).
- `SangeetYantra.apk` — Ready-to-install Android APK (`v1.1.0`, Android 7.0+).
- `logo.jpg` — Official Sangeet Yantra app icon.
- `android-app/` — Native Android WebView & AppWidget Gradle project source.
- `vercel.json`, `robots.txt`, `sitemap.xml`, `.gitignore` — Deployment, SEO, and GitHub configuration.

## Deploy on Vercel

1. Push this repository to GitHub (or import the folder directly in Vercel).
2. Vercel uses `vercel.json` automatically:
   - `/` serves `marketing-showcase.html`
   - `/app` and `/index.html` serve the web application
   - `/SangeetYantra.apk` downloads the Android APK with the proper `application/vnd.android.package-archive` MIME type.

## Features

- **Live Nepali Radio & TV:** 50+ fetchable stations & IPTV channels, stream health checking, custom URL support, and favorites.
- **Device Music & Video Player:** Automatic device folder / Android MediaStore scanning without manual file picking.
- **Combined Timer:** Radio alarms (with fallback chime if a stream is offline) and sleep timer countdown.
- **Radio Recording:** Record CORS-enabled streams directly in-app and replay or download clips.
- **YouTube Playlists:** Save and organize YouTube video links into custom playlists with an embedded player and external fallback.
- **Bilingual UI & Calendar:** Instant English / नेपाली toggle with accurate AD / Bikram Sambat (BS) calendar.
- **Android Home Screen Widgets:** Radio (Prev/Play-Pause/Next), Multi-Alarm toggle widget, Now Playing, and Quick Shortcuts.

---

Presented by **Shree Ganesh Prasad Neupane** (`ganeshgpn@gmail.com`)
