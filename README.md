# FuelTrack AI

Native Android app (Kotlin + Jetpack Compose + Room). Dark UI, green accent, one-hand layout.

## Features
- Daily calories + protein / carbs / fat with animated ring and bars
- Breakfast, Lunch, Dinner, Snacks; add, edit, delete (with Undo)
- Today starts empty at midnight; every past day is kept in History (weekly chart + per-day view)
- Recent foods for quick re-logging
- **AI food scanner**: take a photo or pick one from the gallery. Claude vision identifies each food
  separately, estimates grams, calories and macros per item, shows a confidence level, and tells you
  these are estimates. You can edit names, change portions (+/- 10 g or type), re-estimate a renamed
  food, remove or add items, then save to a meal.
- All data stored locally (Room database). Only the photo you scan is sent to the AI API.

## Get the APK (pick one)

### A) Android Studio (easiest to debug)
1. Install Android Studio (Ladybug or newer).
2. File > Open > select this `FuelTrackAI` folder. Let Gradle sync (needs internet, first time ~5 min).
3. Plug in your Galaxy A36 (USB debugging on) and press Run, or Build > Build APK(s).

### B) No installs: GitHub builds it for you
1. Create a free GitHub repo and upload everything in this folder, including the hidden `.github` folder.
2. Open the repo > Actions > "Build FuelTrack AI APK" > Run workflow (it also runs on every push).
3. When it finishes, open the run and download the `FuelTrackAI-apk` artifact. Unzip it to get `app-debug.apk`.
4. Send the APK to your phone, tap it, and allow "Install unknown apps" for your browser or Files app.

## First run
1. Settings > AI food scanner > paste your Anthropic API key (console.anthropic.com) > Save.
2. Today > Scan food > photograph your plate.

Default model: `claude-sonnet-5-5` (switch to Haiku for speed or Opus for accuracy in Settings).
Each scan is one API call, billed to your Anthropic account.

## Notes
- The API key is kept in the app's private storage on the phone. For a public release, route requests
  through your own backend instead of shipping a user key.
- All AI code is in `ai/AiClient.kt`; swapping to another vision provider only touches that file.
- Calorie estimates from photos are approximate. Portion size is the biggest source of error.
