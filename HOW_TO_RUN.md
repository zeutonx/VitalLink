# How to run VitalLink

Quick start. Full instructions, troubleshooting and the demo account are in [README.md](README.md) › Install and run;
every tool and library with its version is in [REQUIREMENTS.md](REQUIREMENTS.md).

The finished app is live at **https://vital-link-flax.vercel.app** (the free API host sleeps when idle, so the first
request can take about a minute).

All commands run from the project folder (the one holding this file), unless a step says `backend`.

## Option A: website with sample data (5 minutes)

Needs **Node.js 22 or newer**. Nothing is saved in this mode.

```
npm install
npm run web
```

Open http://localhost:5173. Press Ctrl+C to stop.

## Option B: the full app (website + API + database)

Needs **Node.js 22+**, **Java JDK 25** and **Docker** (Docker Desktop, or Docker inside WSL on Windows).
Maven and PostgreSQL are not needed: the Maven wrapper and Docker provide them.

**1. Install and create the settings files (once)**

Windows (PowerShell):

```powershell
npm install
copy backend\.env.example backend\.env
copy apps\web\.env.example apps\web\.env.local
```

macOS / Linux:

```bash
npm install
cp backend/.env.example backend/.env
cp apps/web/.env.example apps/web/.env.local
```

In `backend/.env` set `POSTGRES_PASSWORD` to a password of letters and numbers, put the same password in place of
`change-me` in `DATABASE_URL`, and set `DEV_JWT_SECRET` to 32+ random characters
(`node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"` prints one).

**2. Terminal 1, the database** (in `backend`)

```
docker compose up
```

Wait for `database system is ready to accept connections`.

**3. Terminal 2, the API** (in `backend`)

```
.\mvnw.cmd spring-boot:run      # Windows
./mvnw spring-boot:run          # macOS / Linux
```

The first run downloads libraries (a few minutes). Ready when http://localhost:8000/ready shows `{"status":"ready"}`.

**4. Terminal 3, the website** (project folder)

```
npm run web
```

Open http://localhost:5173 and choose **Create Account**.

| Address | What it is |
|---|---|
| http://localhost:5173 | The website |
| http://localhost:8000/docs | API explorer (Swagger UI) |
| http://localhost:8025 | Mailpit: emails sent locally (password resets) |

**Optional: a demo account with 90 days of data.** See README.md › Demo account (two commands in `backend`).

**Trying sharing between two local accounts:** a share only reaches a confirmed email. Locally, the person
receiving it confirms by choosing **Forgot password?** on the sign-in page, opening the email in Mailpit
(http://localhost:8025) and setting a password from the link. The share then shows under **Family**.

## Run the tests

| Tests | Command | Where |
|---|---|---|
| Website unit tests (102) | `npm test` | project folder |
| Type check | `npm run typecheck` | project folder |
| Production build | `npm run web:build` | project folder |
| API tests (needs the database from step 2) | `.\mvnw.cmd verify` / `./mvnw verify` | `backend` |
