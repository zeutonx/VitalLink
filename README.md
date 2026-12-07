# VitalLink

A free health and fitness web app for people in the Dallas area. Each person owns their data: vitals, workouts,
nutrition, goals, medications, appointments and medical records. It leaves their account only through a share they
create and can revoke.

Group capstone, The University of Texas at Arlington, Group 2: Amrit Gautam, Dinesh Chaudhary, Shreenibash Shrestha,
Sudip Ghorasaini.

**To run it, start with [HOW_TO_RUN.md](HOW_TO_RUN.md)** (quick start); the full guide is under
[Install and run](#install-and-run) below, and every tool and library is listed in [REQUIREMENTS.md](REQUIREMENTS.md).

| | |
|---|---|
| **Website** | https://vital-link-flax.vercel.app |
| **API** | https://vitallink-9p4d.onrender.com (`/ready` for health) |
| **Design** | Figma file `JuPJkw5r1aAtdgRQk2UuaA` |
| **Android app** | [vitallink-sync.apk](https://github.com/zeutonx/VitalLink/releases/download/android-latest/vitallink-sync.apk) (latest build) |

## What it does

- **Dashboard and My Health:** a health score, today's vitals, activity, sleep, heart, body and wellbeing views,
  computed from the person's own readings in 5-minute blocks.
- **Health data in:** Apple Health export, an iPhone Shortcut, the Android app (Health Connect), Fitbit and Pixel
  Watch (Google Health), Bluetooth devices in Chrome or Edge, a CSV, or typed readings.
- **Workouts, nutrition and goals:** training plans and personal records; food search (VitalLink's list plus USDA
  FoodData Central), barcode scanning (Open Food Facts), recipes and water; goals checked against real data.
- **Care and records:** medications with dose reminders, appointments with a doctor search (NPI Registry), lab
  results, medical documents and an Emergency Medical ID.
- **Sharing and security:** share chosen kinds of data with a doctor or family member for a set time, revoke at any
  time, see every access in a log. Google sign-in, two-step verification, data export and account deletion.

## How it fits together

```mermaid
flowchart LR
  B[Web portal<br/>React, on Vercel] -->|HTTPS + token| A[API<br/>Java 25, Spring Boot, on Render]
  B -->|sign in| S1[Supabase Auth]
  S1 -. public keys .-> A
  A --> S2[(Supabase Postgres)]
  A -->|signed links| S3[(Supabase Storage)]
  B -. files via signed links .-> S3
  P[Android app and<br/>iPhone Shortcut] -->|phone token| A
  A --> X[Google Health, USDA FoodData Central,<br/>Open Food Facts, NPI Registry, Brevo email]
```

Everything runs on free plans. The server is Java; the Android app is Java with one small Kotlin file. Only the API
talks to the database. Outside services get only what they need: search words, a barcode, or (for Google Health)
the person's own consent.

## Repository

```
apps/web/        The web portal (React 19, Vite, React Router, CSS modules)      → apps/web/README.md
packages/api/    API client, sample data, form rules, screen view-models         → packages/api/README.md
packages/tokens/ Design tokens generated from Figma variables
packages/assets/ Icons generated from the Figma icon components
backend/         The API (Java 25, Spring Boot 4.1, PostgreSQL, Flyway)          → backend/README.md
android/         VitalLink Sync, the Android helper app (Health Connect)          → android/README.md
scripts/         Icon generator and the screenshot tool
presentation/    The final presentation
VitalLink_Final_Report.docx / .pdf   The final project report (INSY 4325)
```

## Install and run

| You want to | Do this | You need |
|---|---|---|
| Use the finished app | Open https://vital-link-flax.vercel.app | A browser |
| Try the website with sample data (nothing is saved) | [Option A](#option-a-website-only) | Git, Node.js |
| Run everything: website, API and database | [Option B](#option-b-the-full-app) | Git, Node.js, Java 25, Docker |

Commands marked **Windows** are for PowerShell. No online accounts or API keys are needed to run it locally.

### Install the tools

| Tool | Version | Needed for |
|---|---|---|
| Git | any current | Getting the code |
| Node.js (includes npm) | 22 or newer | The website |
| Java JDK | 25 | The API (Option B) |
| Docker with Compose | current | The local database and mail catcher (Option B) |

Maven and PostgreSQL aren't needed: the Maven wrapper and Docker provide them.

**Windows:**

```powershell
winget install --id Git.Git -e
winget install --id OpenJS.NodeJS.LTS -e
winget install --id EclipseAdoptium.Temurin.25.JDK -e
winget install --id Docker.DockerDesktop -e
```

Open a new terminal afterwards and start Docker Desktop. To use Docker without Docker Desktop, see
[Docker inside WSL](#docker-inside-wsl).

**macOS** (with [Homebrew](https://brew.sh)):

```bash
brew install git node
brew install --cask temurin@25 docker-desktop
```

Then open Docker from Applications.

**Linux** (Ubuntu or Debian):

```bash
sudo apt update && sudo apt install -y git curl
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
```

Log out and back in so Docker works without `sudo`. Install Node.js from https://nodejs.org and JDK 25 from
https://adoptium.net, because the versions in `apt` may be too old.

**Check them** (any system). With Docker inside WSL, run the last one in Ubuntu:

```
git --version
node -v
java -version
docker compose version
```

### Required packages

You don't install these one by one. The commands in the steps below install them all, at the versions fixed in
`package-lock.json` and `backend/pom.xml`.

| Installed by | Packages |
|---|---|
| `npm install` (website) | react and react-dom 19.2.3, react-router-dom 6.30.6, @supabase/supabase-js 2.118.0, qrcode 1.5.4, @fontsource/inter and @fontsource/roboto-mono 5.3.0 |
| `npm install` (build and tests) | vite 5.4.21, @vitejs/plugin-react 4.7.0, vite-plugin-svgr 4.5.0, typescript 5.9.3, vitest 3.2.7, openapi-typescript 7.13.0, @types/react 19.2.18, @types/react-dom 19.2.7, @types/qrcode 1.5.6 |
| `mvnw` (API) | Spring Boot 4.1.2 (Web MVC, Validation, JDBC, Flyway, Mail), PostgreSQL driver, flyway-database-postgresql, spring-security-crypto, nimbus-jose-jwt 10.10, springdoc-openapi 3.1.1 |
| `mvnw` (build and tests) | Maven 3.9.16, Spring Boot Test, JaCoCo 0.8.15, Spotless 3.10.4 with palantir-java-format 2.102.0 |
| `docker compose up` | postgres:16-alpine, axllent/mailpit:v1.27 |
| `pip` (optional scripts) | playwright 1.48 or newer, plus its Chromium |
| GitHub Actions (Android app only) | JDK 17, Gradle 8.11.1, Android Gradle plugin 8.10.1, Kotlin 2.1.0, Android SDK 36, Health Connect client 1.1.0, WorkManager 2.10.0, Guava 33.3.1, activity-ktx 1.9.3, Play services code scanner 16.1.0, JUnit 4.13.2, org.json 20240303 |

You also need:

- An internet connection for the first install.
- A current browser. Pairing Bluetooth devices needs Chrome or Edge.
- Free local ports 5173 (website), 8000 (API), 5432 (database), 1025 and 8025 (Mailpit).

What each package is for is in [REQUIREMENTS.md](REQUIREMENTS.md).

### Option A: website only

```
git clone https://github.com/zeutonx/VitalLink.git
cd VitalLink
npm install
npm run web
```

Open http://localhost:5173. Press Ctrl+C in the terminal to stop it. Sample data is used as long as
`apps/web/.env.local` doesn't exist.

### Option B: the full app

It runs as three parts, each in its own terminal: the database, the API and the website.

#### 1. Get the code

```
git clone https://github.com/zeutonx/VitalLink.git
cd VitalLink
npm install
```

Run `npm install` in the repository root only, never inside `apps/` or `packages/`.

#### 2. Create the settings files (once)

In the repository root:

**Windows:**

```powershell
copy backend\.env.example backend\.env
copy apps\web\.env.example apps\web\.env.local
```

**macOS and Linux:**

```bash
cp backend/.env.example backend/.env
cp apps/web/.env.example apps/web/.env.local
```

Edit `backend/.env`:

| Setting | Change it to |
|---|---|
| `POSTGRES_PASSWORD` | A database password you choose. Use only letters and numbers, because it also goes in a URL |
| `DATABASE_URL` | Replace `change-me` with that same password |
| `DEV_JWT_SECRET` | A random string of 32 or more characters (the command below prints one) |

```
node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"
```

Leave everything else as it is. `apps/web/.env.local` already points at the local API. Git ignores both files.

#### 3. Terminal 1: the database

```
cd backend
docker compose up
```

Wait for `database system is ready to accept connections` and leave it running.

#### 4. Terminal 2: the API

**Windows:**

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

**macOS and Linux:**

```bash
cd backend
./mvnw spring-boot:run
```

The first run downloads libraries and takes a few minutes. The API creates the database tables itself. It's ready when
http://localhost:8000/ready shows `{"status":"ready"}`. Leave it running.

#### 5. Terminal 3: the website

In the repository root:

```
npm run web
```

Open http://localhost:5173, choose **Create Account** and sign up, or load the [demo account](#demo-account).

| Address | What it is |
|---|---|
| http://localhost:5173 | The website |
| http://localhost:8000/docs | API explorer (Swagger UI) |
| http://localhost:8025 | Mailpit: emails sent locally, such as password resets |

#### Next time

Steps 1 and 2 are done once. After that, start terminals 1, 2 and 3 in that order. To update, run `git pull` and then
`npm install`, and restart the API.

To stop, press Ctrl+C in each terminal. Your data is kept. To delete the local database and start again, run
`docker compose down -v` in `backend`; **this erases all local data**.

### Demo account

Optional. Creates `demo@example.com` with 90 days of data. Start the API once first, so the tables exist, and keep the
database running. Running it again replaces the demo account's data. The password needs 12 or more characters with a
number and a symbol.

**Windows** (in `backend`):

```powershell
.\mvnw.cmd -q compile exec:java "-Dexec.mainClass=com.vitallink.api.tools.DemoSeed"
$env:VITALLINK_PASSWORD = "choose-a-password-1!"
.\mvnw.cmd -q compile exec:java "-Dexec.mainClass=com.vitallink.api.tools.SetPassword" "-Dexec.args=demo@example.com"
```

**macOS and Linux** (in `backend`):

```bash
./mvnw -q compile exec:java -Dexec.mainClass=com.vitallink.api.tools.DemoSeed
VITALLINK_PASSWORD='choose-a-password-1!' ./mvnw -q compile exec:java -Dexec.mainClass=com.vitallink.api.tools.SetPassword -Dexec.args=demo@example.com
```

Then sign in at http://localhost:5173/sign-in.

### Sharing between two local accounts

Shares only reach a confirmed email. Online, Supabase confirms it at sign-up. Locally, the person receiving a share
confirms it by choosing **Forgot password?** on the sign-in page, opening the email at http://localhost:8025 (Mailpit)
and setting a password from the link. Their **Family** page then shows the person who shared.

### Docker inside WSL

For Windows without Docker Desktop:

1. Run `wsl --install -d Ubuntu`, restart if asked, and open Ubuntu.
2. In Ubuntu, install Docker with the three Linux commands above, then close and reopen Ubuntu.
3. In place of step 3, run Docker in Ubuntu from the project's `backend` folder. Windows drives are under `/mnt`, so
   `C:\Projects\VitalLink` is `/mnt/c/Projects/VitalLink`:

```bash
cd /mnt/c/Projects/VitalLink/backend
docker compose up
```

Keep that window open: WSL shuts down, and the database with it, when nothing is using it. Everything else runs in
PowerShell as usual.

### Run the tests

| Tests | Where | Windows | macOS and Linux |
|---|---|---|---|
| Website unit tests | Repository root | `npm test` | `npm test` |
| Website type check | Repository root | `npm run typecheck` | `npm run typecheck` |
| API tests | `backend` | `.\mvnw.cmd test` | `./mvnw test` |

API tests use a separate database (`vitallink_test`). Start the database first: without it, tests that need it are
skipped.

### Helper scripts (Python)

Optional, and not needed to run the app. They need Python 3.12 or newer. `scripts/write-icons.py` regenerates icons and
needs no packages. `scripts/shoot.py` takes screenshots and needs:

**Windows:**

```powershell
$env:PYTHONUTF8 = "1"
py -m pip install -r scripts\requirements.txt
py -m playwright install chromium
```

**macOS and Linux:**

```bash
python3 -m pip install -r scripts/requirements.txt
python3 -m playwright install chromium
```

### Common problems

| Problem | Fix |
|---|---|
| `npm.ps1 cannot be loaded because running scripts is disabled` (Windows) | `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`, or use Command Prompt |
| `docker` isn't recognized, or it can't connect to the Docker daemon | Start Docker Desktop. With Docker inside WSL, run Docker commands in Ubuntu |
| Docker permission denied (Linux, WSL) | Log out and back in after `usermod` |
| `set in .env` error from Docker | `backend/.env` is missing: do step 2, and run Docker from `backend` |
| `DATABASE_URL isn't set` | `backend/.env` is missing, or the API wasn't started from `backend` |
| API says it can't connect to the database | Check that terminal 1 is running and `DATABASE_URL` uses `127.0.0.1` |
| `password authentication failed` | The passwords in `POSTGRES_PASSWORD` and `DATABASE_URL` must match. Docker keeps the first one it was started with; to change it, run `docker compose down -v` (erases local data) |
| `Unsupported class file`, `release version 25 not supported` | `java -version` must show 25, and `JAVA_HOME`, if set, must point at JDK 25 |
| `mvnw: Permission denied` (macOS, Linux) | `chmod +x mvnw` |
| Port 5432 already in use | Change `POSTGRES_PORT` in `backend/.env`, and the port in `DATABASE_URL` to match |
| Port 5173 already in use | Stop the other program. If Vite moves to another port, the API refuses its requests |
| Port 8000 already in use | Stop the other program, or set `PORT` in `backend/.env` and the same port in `VITE_API_URL` (`apps/web/.env.local`) |
| The website shows sample data and doesn't save | `apps/web/.env.local` is missing: do step 2, then restart `npm run web` |

These steps were run on Windows 11 with Docker inside WSL Ubuntu, in an existing checkout. Fresh installs and the macOS,
Linux and Docker Desktop commands haven't been run.

## Everyday commands

| Command | What it does |
|---|---|
| `npm run web` | Website on port 5173 |
| `npm run web:build` | Production build (includes the type check) |
| `npm run typecheck` | Type check, including that the screens match the API's schema |
| `npm test` | Frontend unit tests |
| `npm run api:types` | Regenerate API types from a running backend |
| `npm run tokens` | Regenerate tokens after editing `figma-variables.json` |
| `cd backend && ./mvnw verify` | All backend tests with coverage (needs Postgres) |
| `cd backend && ./mvnw spotless:apply` | Format the Java code |

The Android app needs no local setup: GitHub Actions tests and builds it on every change to `android/` and
publishes the APK linked above. To build it yourself, see [android/README.md](android/README.md).

## Configuration

**Vercel (website)**

| Variable | Value |
|---|---|
| `VITE_API_URL` | The API's address. Unset means sample data. |
| `VITE_SUPABASE_URL` | The Supabase project's address |
| `VITE_SUPABASE_PUBLISHABLE_KEY` | The public key. Never the secret key. |
| `VITE_SUPABASE_GOOGLE` | `1` to offer Google sign-in |
| `VITE_ANDROID_APK_URL` | Optional: where Android phone › Download the app points (default: the latest release) |
| `VITE_IPHONE_SHORTCUT_URL` | Optional: an iCloud link to a built VitalLink Shortcut. With it, the iPhone dialog offers the Shortcut to install (link and QR code); without it, the dialog explains how to build one |

These are built into the site, so redeploy after changing them.

**Render (API):** see the configuration table in [backend/README.md](backend/README.md). Optional features stay off
until their variable is set:

| Feature | Variables |
|---|---|
| Google sign-in | `GOOGLE_CLIENT_ID` |
| Fitbit and Pixel Watch (Google Health) | `GOOGLE_HEALTH_CLIENT_SECRET`, `CONNECTION_KEY` (32 random bytes, base64) |
| Food search from USDA | `USDA_API_KEY` (free at https://fdc.nal.usda.gov/api-key-signup) |
| Email (password resets, sign-up) | `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` |

**Supabase:** a private `records` bucket, email confirmation on, the site's address under URL Configuration, and an
SMTP provider for email. Never commit secrets: `.env*` files are ignored by git, and this repository is public.

## Health data

A website can't read a phone's health store directly, so data arrives in these ways, all under Settings › Connected
Devices › Add a device. Sending the same readings again updates them instead of doubling them.

| Way | How it works |
|---|---|
| **iPhone (Apple Health)** | An Apple Shortcut on the phone sends the last 2 days every night with an upload-only key from the website. No app needed |
| **Apple Health export** | Upload `export.zip` from the Health app, for the full history |
| **Android phone** | The VitalLink Sync app reads Health Connect (Samsung Health, Google Fit and others) every 3 hours. Link it with a one-time code from the website. Its Food screen scans barcodes, searches foods and logs meals |
| **Fitbit or Pixel Watch** | Connect a Google account once (Google Health API); it syncs on Sync now, and whenever the nightly job is run by hand |
| **Bluetooth** | Pair a strap, cuff, scale, oximeter or glucose meter in Chrome or Edge |
| **CSV or typed readings** | A file of `start,metric,value`, or Add Reading |

The iPhone Shortcut and the Android app have been tested only against the API, not yet on real phones. Google
Health has been tested against a stand-in for Google, not the real service.

## Documentation

| Document | Contents |
|---|---|
| [apps/web/README.md](apps/web/README.md) | Website structure and how to add a screen |
| [packages/api/README.md](packages/api/README.md) | Client, view-models, form rules, sample data |
| [backend/README.md](backend/README.md) | Running, configuring and deploying the API |
| [backend/docs/README.md](backend/docs/README.md) | Index of the design docs and test report |
| [android/README.md](android/README.md) | The Android helper app: how it links, reads and syncs |
| [REQUIREMENTS.md](REQUIREMENTS.md) | Every tool and library, with versions |
