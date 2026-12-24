# Tamil Catalogue for CloudStream 3

A smart **Tamil-first** (with optional **English**) TMDB catalogue extension for **CloudStream 3**. It tracks what you open locally on your device so your **Home screen** and **Related** section automatically recommend titles matching the **language and genre** you watch.

## Features
- **Personalized Home Rows (automatic after opening any title):**
  - **Because you watched `<Title>`** — TMDB recommendations ranked by matching language & genre
  - **Picked for You (`<Top Language>` · `<Top Genre>`)** — dynamically discovered from your viewing habits
- **Tamil Catalogue Rows:**
  - Trending Tamil Movies
  - New Tamil Releases (last 90 days)
  - Top Rated Tamil Classics
  - Tamil Action & Thriller
  - Tamil Comedy & Drama
  - Tamil Web Series
- **English Rows (toggleable in Settings):**
  - Trending English Movies
  - Top Rated English Movies
  - Popular English Series
- **Smart Details Page:** Full metadata, IMDb/TMDB score, cast, official YouTube trailer, TMDB ID sync, and language/genre-prioritized related titles (with automatic Discover fallback for older/niche Tamil films).
- **Tamil-First Search:** Multi-search puts Tamil results first, English next, then other languages.

## How to Install in CloudStream
1. Push this repo to GitHub (`kkirankumarrr/TamilCatalogue`) and let **GitHub Actions** finish its first build (it creates the `builds` branch with `TamilCatalogueProvider.cs3` and `plugins.json`).
2. In **CloudStream**: go to **Settings → Extensions → Add repository**.
3. Paste this repository URL:
   ```
   https://raw.githubusercontent.com/kkirankumarrr/TamilCatalogue/main/repo.json
   ```
4. Open the added repository and install **Tamil Catalogue**.
5. Tap the **Settings (gear icon)** next to **Tamil Catalogue** and paste your free **TMDB v3 API key** (get one at https://www.themoviedb.org/settings/api).
6. Select **Tamil Catalogue** as your **Home Screen** provider and pull to refresh!

## Settings Inside CloudStream
- **TMDB API Key (v3)**
- **Include English rows on Home screen** (on by default)
- **Show personalized rows based on what I view** (on by default)
- **Clear History** button (also shows your current last-viewed title, preferred language, and top genre)

> **Note:** This is a pure catalogue/discovery extension powered by TMDB metadata and official YouTube trailers. It does not scrape or host copyrighted video streams.
