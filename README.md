# CityLens — Weather, Culture & Travel Guide

**Discover the City. Understand the Culture. Travel Smarter.**

CityLens is an offline-first native Android travel companion built with **Jetpack Compose**, **Material Design 3**, **Clean Architecture + MVVM**, **Hilt**, **Room**, **DataStore**, **Firebase AI Logic**, **OpenWeather**, **TomTom**, and **ML Kit**.

---

## Key Features

- **Location-Aware Weather Dashboard**: Automatic GPS city detection (`FusedLocationProviderClient`), current metrics, feels-like, wind, humidity, visibility, pressure, UV index, AQI, sunrise/sunset, 24-hour trajectory, 7-day forecast, pull-to-refresh, and global city search with **Return to My Location**.
- **AI City Explorer (Firebase AI Logic)**: Keyless App Check-protected Gemini streaming (`gemini-4-hydrogen` with `gemini-3.5-flash-lite` failover) delivering City Overview, Name Etymology & Original Language, Founding & History, Cultural Highlights, and Practical Travel Insights.
- **Visual Atlas Gallery**: 3–10 curated photos per city sourced from Wikimedia Commons (keyless), Unsplash, and Pexels with Carousel, Grid, and Full-Screen pinch-to-zoom viewer.
- **Landmark Explorer & TomTom Navigation**: Filterable landmark categories (*Historical, Religious, Architecture, Museums, UNESCO, Nature, Cultural*), interactive pan/zoom city map, nearby attractions/hotels/restaurants search, route distance & ETA preview, and turn-by-turn external map launch.
- **Local Language Assistant**: Automatic language detection (e.g., *Addis Ababa → Amharic*, *Paris → French*, *Rome → Italian*, *Tokyo → Japanese*), 25+ categorized essential phrases with copy & TTS playback, and live Speech-to-Text (`SpeechRecognizer`) + ML Kit / Gemini translation.
- **Offline Resilience & Background Sync**: Room caching for recent cities, weather snapshots, AI guides, landmarks, and saved phrases, backed by DataStore preferences and `WorkManager` periodic updates.

---

## Architecture Diagram

```
┌──────────────────────────────────────────────────────────────────────┐
│                   Presentation Layer (Compose M3)                    │
│   WeatherScreen │ ExploreScreen │ LandmarksScreen │ LanguageScreen   │
│                 └─── ViewModels (StateFlow<UiState>) ───┘            │
└──────────────────────────────────┬───────────────────────────────────┘
                                   │
                                   ▼
┌──────────────────────────────────────────────────────────────────────┐
│                            Domain Layer                              │
│     Use Cases (Location, Search, Guide, Landmarks, Translation)      │
│                   Repository Interfaces & Models                     │
└──────────────────────────────────┬───────────────────────────────────┘
                                   │
                                   ▼
┌──────────────────────────────────────────────────────────────────────┐
│                         Data Layer (Hilt DI)                         │
│  Remote: Firebase.ai │ OpenWeather/Open-Meteo │ TomTom/OSM/OSRM      │
│          Wikimedia Commons / Unsplash / Pexels                       │
│  Local:  Room DB │ DataStore │ Coil Cache │ ML Kit │ WorkManager     │
└──────────────────────────────────────────────────────────────────────┘
```

---

## API Key & Setup Guide

### 1. Gemini AI (Keyless via Firebase AI Logic)
CityLens uses **Firebase AI Logic** (`Firebase.ai`) authenticated via **Firebase App Check** (`DebugAppCheckProviderFactory` in debug, `RecaptchaAppCheckProviderFactory` in release). No `GEMINI_API_KEY` is stored in the APK or `.env`.

### 2. Third-Party Keys (AI Studio Secrets Panel)
Configure optional third-party keys in the **Secrets panel in AI Studio** (automatically injected via `.env` into `BuildConfig` at build time):

| Variable | Purpose | Fallback when omitted |
| --- | --- | --- |
| `OPENWEATHER_API_KEY` | OpenWeather Geocoding, One Call 3.0 / 2.5, Air Quality | Open-Meteo & Nominatim (keyless) |
| `TOMTOM_API_KEY` | TomTom Map Tiles, Nearby Search, Reverse Geocoding, Routing | OpenStreetMap Tiles, Nominatim & OSRM (keyless) |
| `UNSPLASH_API_KEY` | Optional editorial city photography | Wikimedia Commons (keyless) |
| `PEXELS_API_KEY` | Optional cityscape photography | Wikimedia Commons (keyless) |

> **Security Note**: Keys packaged in `BuildConfig` are suitable for prototype/personal builds. Before distributing publicly on Google Play, proxy third-party weather and maps requests through a backend service (e.g., Firebase Cloud Functions) so keys cannot be extracted from a decompiled APK.

---

## Building & Running Tests

- **Debug APK Build**: `./gradlew :app:assembleDebug`
- **Unit & Robolectric UI Tests**: `./gradlew :app:testDebugUnitTest`
