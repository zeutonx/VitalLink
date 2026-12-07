# VitalLink Sync (Android helper app)

A small Android app that reads **Health Connect** (the Android 14+ system health store; on Android 8 to 13 the
Health Connect app) and uploads it to a VitalLink account. The web portal can't read Health Connect itself: it only
exists on the phone.

## How it works
1. On the website: Settings › Connected Devices › Add a device › **Android phone** shows a code (10 minutes, one use).
2. In the app: type the code → `POST /v1/phone/link` returns a token that can **only upload** readings
   (`POST /v1/phone/ingest`) and say whose account it is (`GET /v1/phone/status`). The server keeps only its hash.
3. **Allow access** asks Health Connect for read permissions (activity, heart, blood pressure, glucose, oxygen,
   temperature, weight, body fat, sleep, plus background and history reading).
4. A WorkManager job syncs about every 3 hours with a network (and on **Sync now**): readings since the last sync
   (6 hours of overlap) or the last 30 days, turned into 5-minute buckets (`Buckets.kt`, the same rules as the server's
   Apple Health import), uploaded in batches of ≤ 5,000 with an idempotency key. The server upserts, so overlap and
   retries never double anything. Readings are stored with the source `health_connect`.
5. Removing the phone on the website voids the token; the app notices on its next upload and unlinks itself.

## Food
**Food** on the main screen opens the food log (the same log as the website's Nutrition page):
- **Scan a barcode**: Google's code scanner (Play services draws the camera, so the app needs no camera permission)
  reads EAN-13/EAN-8/UPC-A/UPC-E (UPC-E is expanded to UPC-A). VitalLink looks the product up in Open Food Facts and
  logs one serving straight away in the meal that fits the time of day, then offers **Undo** and **Change amount**.
  A product Open Food Facts doesn't know opens **Add a food**.
- **Search for a food**: your foods, VitalLink's list and USDA FoodData Central (per 100 g). Pick one, type the grams
  and the calories are worked out as you type (`kcal per 100 g × grams ÷ 100`, the server's rule); **Log it**.
- **Add your own food**: name, calories, protein, carbs and fat per 100 g from the label, and a serving size.
- **Today** shows calories against the daily target, the macros and today's meals.

The calls are `/v1/phone/foods/search`, `/v1/phone/foods/barcode/{code}`, `POST /v1/phone/foods`,
`POST /v1/phone/meals`, `DELETE /v1/phone/meals/{id}` and `GET /v1/phone/nutrition/today`, with the phone's token.
A phone linked before this version works without linking again.

Written in Java, except `HealthConnectBridge.kt`: Google's Health Connect client is Kotlin-only (every read is a
suspend function), so that one small file wraps the calls the Java code needs as ordinary blocking methods.

| File | What it does |
|---|---|
| `MainActivity.java` | The main screen: link, Food, allow access, sync now, unlink |
| `FoodActivity.java` | The food log: scan a barcode, search, add a food, log, undo, today's totals |
| `Food.java` | A food and today's totals from the server; calories for grams, meal by time of day, UPC-E → UPC-A |
| `Reader.java` | Health Connect → buckets (totals through Health Connect's own 5-minute aggregation) |
| `Buckets.java` | 5-minute buckets, one source per total, ranges matching `backend/…/health/Catalogue.java` |
| `Api.java` | The server calls (HttpURLConnection + org.json, no networking library) |
| `SyncWorker.java` | The background sync (WorkManager) |
| `PrivacyActivity.java` | Why the app reads health data (shown from Health Connect's permission screens) |
| `HealthConnectBridge.kt` | The Kotlin-only Health Connect calls, as blocking methods for Java |

## Build
No Android SDK is needed on your computer: GitHub Actions (`.github/workflows/android.yml`) runs the unit tests and
builds `app-debug.apk` on every push to `android/`. Download it from the run's **Artifacts**, copy it to the phone and
open it (allow "Install unknown apps" for your file manager or browser). Every build on `main` also replaces the
APK on the `android-latest` release, the link Settings › Connected Devices › Android phone offers:
https://github.com/zeutonx/VitalLink/releases/download/android-latest/vitallink-sync.apk. All builds are signed with
the same debug key (`app/debug.keystore`), so a newer APK installs over the old one. It's free; publishing on Google Play would
cost a one-time $25 and a review of the health permissions.

Locally, with Android Studio or the command-line SDK and Gradle 8.11: `gradle -p android testDebugUnitTest assembleDebug`.
On the emulator the server is `http://10.0.2.2:8000` (the app's Server field), which needs cleartext allowed; the
default is the production API.
