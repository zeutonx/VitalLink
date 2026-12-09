# VitalLink

## Run the full app locally

Run the React portal, Spring Boot API, PostgreSQL, and a local email inbox. You can create an account, save data, and test password resets without a cloud account or API keys.

### 1. Install the prerequisites

| Tool | Used for |
|---|---|
| Git | Clone the repository |
| Node.js 22+ with npm | Install the web dependencies and run Vite |
| JDK 25 | Build and run the API |
| Docker with Compose v2 or newer | Run PostgreSQL 16 and Mailpit |

Check your setup with `git --version`, `node --version`, `npm --version`, `java -version`, and `docker compose version`. If `JAVA_HOME` is set, point it at JDK 25. The Maven wrapper downloads Maven for you. See [REQUIREMENTS.md](REQUIREMENTS.md) for dependency versions and optional tooling.

### 2. Clone the repository and configure it

```sh
git clone https://github.com/zeutonx/VitalLink.git
cd VitalLink
npm ci
```

Create the local settings files once. Reuse them on subsequent runs.

**macOS and Linux**

```sh
cp backend/.env.example backend/.env
cp apps/web/.env.example apps/web/.env.local
```

**Windows PowerShell**

```powershell
Copy-Item backend/.env.example backend/.env
Copy-Item apps/web/.env.example apps/web/.env.local
```

In `backend/.env`, set `POSTGRES_PASSWORD` to a local password using letters and digits. Replace `change-me` in `DATABASE_URL` with the same password. Set `DEV_JWT_SECRET` to the value printed by this command.

```sh
node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
```

The web settings already point at the local API. Leave the Supabase settings unset to use local email and password accounts. Git ignores both settings files.

### 3. Start PostgreSQL and Mailpit

From the repository root, with Docker running:

```sh
cd backend
docker compose up -d --wait
```

[backend/docker-compose.yml](backend/docker-compose.yml) defines both services. Docker keeps the database in the `pgdata` volume across restarts.

### 4. Start the API

In the same terminal, from `backend`:

| Shell | Command |
|---|---|
| macOS or Linux | `./mvnw spring-boot:run` |
| Windows PowerShell | `.\mvnw.cmd spring-boot:run` |

The first startup downloads dependencies and applies the database migrations. Wait for [API readiness](http://localhost:8000/ready) to return `{"status":"ready"}`. Leave the API running.

### 5. Start the web app and create an account

In a second terminal, from the repository root:

```sh
npm run web
```

Open [http://localhost:5173](http://localhost:5173), choose **Create Account**, and finish onboarding. Sign out and back in to check that your account was saved. To load sample history into the database, see [Demo account](#demo-account).

| Local service | Address |
|---|---|
| Web portal | <http://localhost:5173> |
| API explorer | <http://localhost:8000/docs> |
| Mailpit inbox for password reset links | <http://localhost:8025> |

Stop the web app and API with Ctrl+C in their terminals, then run `docker compose down` from `backend`. This keeps the database. For the next run, start the services again from step 3.

### Troubleshooting local setup

| Symptom | Check |
|---|---|
| Docker cannot connect | Start Docker Desktop or the Docker daemon. Check `docker compose ps` and `docker compose logs db` from `backend`. |
| The API cannot connect to PostgreSQL | Check that the database is healthy and that the password and port in `DATABASE_URL` match the settings used to initialize PostgreSQL. |
| Port 5432 is taken | Set a free `POSTGRES_PORT` in `backend/.env` and use the same port in `DATABASE_URL`. |
| Port 8000 is taken | Set `PORT` in `backend/.env` and update `VITE_API_URL` in `apps/web/.env.local`. Set `PUBLIC_API_URL` to the same API address for file links. |
| Vite starts on a port other than 5173 | Free port 5173, or set `CORS_ORIGIN` and `WEB_URL` in `backend/.env` to the actual web address. |
| The portal shows sample data | Check that `apps/web/.env.local` sets `VITE_API_URL`, then restart Vite. |

### Website-only demo

Run `npm ci` and `npm run web` from the repository root with `VITE_API_URL` unset. This mode uses sample data and discards changes.

## About VitalLink

A free health and fitness web app for people in the Dallas area. Each person owns their data: vitals, workouts,
nutrition, goals, medications, appointments and medical records. It leaves their account only through a share they
create and can revoke.

Group capstone, The University of Texas at Arlington, Group 2: Amrit Gautam, Dinesh Chaudhary, Shreenibash Shrestha,
Sudip Ghorasaini.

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
  P[Android app and<br/>iPhone Shortcut] -->|upload-only token| A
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

## Local development extras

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

## Run the tests

| Tests | Where | Windows | macOS and Linux |
|---|---|---|---|
| Website unit tests | Repository root | `npm test` | `npm test` |
| Website type check | Repository root | `npm run typecheck` | `npm run typecheck` |
| API tests | `backend` | `.\mvnw.cmd test` | `./mvnw test` |

API tests use a separate database (`vitallink_test`). Start the database first: without it, tests that need it are
skipped.

## Helper scripts (Python)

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
| **Android phone** | The VitalLink Sync app reads Health Connect (Samsung Health, Google Fit and others) every 3 hours. Link it with a one-time code from the website |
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
