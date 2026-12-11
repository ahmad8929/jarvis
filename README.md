# JARVIS — Personal AI Assistant

A personal AI assistant for Android. Kotlin + Jetpack Compose frontend, Go + Gin backend, powered by Google Gemini.

## Repository structure

```
jarvis/
├── android/          Kotlin Android application (Compose, MVVM, Hilt, Retrofit)
│   └── app/src/main/java/com/jarvis/app/
│       ├── auth/         JWT token storage, login/register/refresh
│       ├── briefing/     Daily briefings, context builder
│       ├── data/         Room DAOs, entities, task repository
│       ├── device/       Device capabilities (volume, flashlight, etc.)
│       ├── integrations/ Gmail, Calendar, Weather API calls
│       ├── network/      Retrofit API, auth interceptor, models
│       ├── notification/ Notification channels and helpers
│       ├── alarm/        AlarmManager receivers, boot receiver
│       ├── voice/        STT and TTS managers
│       ├── viewmodel/    MVVM ViewModels
│       └── ui/screens/   Compose screens
└── backend/
    ├── cmd/server/       Entry point
    ├── config/           Environment variable loading
    ├── database/
    │   └── migrations/   SQL migration files (001–005)
    ├── internal/
    │   ├── ai/           Gemini client, intent extraction, memory extraction
    │   ├── auth/         JWT helpers, auth service (register/login/refresh)
    │   ├── handler/      HTTP handlers
    │   ├── integration/  Gmail, Calendar, Weather, OAuth2 + PKCE
    │   ├── model/        Shared types
    │   ├── repository/   Database queries
    │   └── service/      Business logic
    ├── middleware/       CORS, logger, JWT auth middleware
    └── routes/           Route registration
```

## Prerequisites

- **Go 1.27+** — `go version`
- **Android Studio Meerkat** (or any recent version with Compose support)
- **PostgreSQL** — Neon, Supabase, or local (`createdb jarvis`)
- **Gemini API key** — from [Google AI Studio](https://aistudio.google.com/apikey)

## Backend setup

### 1. Configure environment

```bash
cd backend
cp .env.example .env
# Edit .env — fill in DATABASE_URL, GEMINI_API_KEY, JWT_SECRET at minimum
```

Required for core functionality:
```
DATABASE_URL=postgres://user:pass@host/jarvis?sslmode=require
JWT_SECRET=$(openssl rand -hex 32)
GEMINI_API_KEY=your-gemini-key
```

Optional (for integrations):
```
TOKEN_ENCRYPTION_KEY=$(openssl rand -base64 32)
GOOGLE_CLIENT_ID=...
GOOGLE_CLIENT_SECRET=...
WEATHER_API_KEY=...
```

### 2. Run database migrations

Run each migration file in order against your PostgreSQL database:

```bash
psql "$DATABASE_URL" -f database/migrations/001_initial.sql
psql "$DATABASE_URL" -f database/migrations/002_memories.sql
psql "$DATABASE_URL" -f database/migrations/003_tasks.sql
psql "$DATABASE_URL" -f database/migrations/004_integrations.sql
psql "$DATABASE_URL" -f database/migrations/005_auth.sql
```

All migrations use `IF NOT EXISTS` — safe to re-run.

### 3. Start the server

```bash
cd backend
go run ./cmd/server/
# → Listening on http://localhost:8080
```

Or build a binary:
```bash
go build -o jarvis-server ./cmd/server/
./jarvis-server
```

### 4. Verify

```bash
curl http://localhost:8080/health
# {"status":"ok","service":"jarvis"}
```

### 5. Create a user account

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"name":"Test User","email":"test@example.com","password":"password123"}'

curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"password123"}'
# Returns: {"user":{...},"tokens":{"access_token":"...","refresh_token":"...",...}}
```

## Android setup

### 1. Configure backend URL

| Build type | Default URL | Override |
|---|---|---|
| `debug` | `http://10.0.2.2:8080/` (emulator) | Add `BACKEND_BASE_URL=http://192.168.x.x:8080/` to `android/local.properties` |
| `release` | `https://jarvis-backend.onrender.com/` | Add `BACKEND_BASE_URL=https://your-url.onrender.com/` to `android/local.properties` |

`local.properties` is gitignored — safe for local overrides. Never hardcode URLs in source code.

### 2. Build and install

Open `android/` in Android Studio and run on an emulator (API 26+) or physical device.

Or build from the command line (requires JDK 17 — Android Studio's bundled JDK 25 is not compatible with Kotlin 2.1.0's Gradle DSL):
```bash
cd android

# Create local.properties if it doesn't exist
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

# Use Homebrew JDK 17
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export PATH=$JAVA_HOME/bin:$PATH

./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

### 3. First launch

The app shows a login screen. Register an account (backed by your running backend), then log in. The JWT token is stored in `EncryptedSharedPreferences` and refreshed automatically.

## API reference

### Auth (public — no JWT required)

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/auth/register` | Create account |
| POST | `/api/v1/auth/login` | Login → token pair |
| POST | `/api/v1/auth/refresh` | Rotate refresh token |
| POST | `/api/v1/auth/logout` | Revoke refresh token |

### Protected (Bearer JWT required)

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/chat` | AI chat with Gemini |
| GET/POST | `/api/v1/conversations` | Conversation management |
| GET/POST/PATCH/DELETE | `/api/v1/memories` | Memory CRUD |
| GET/POST | `/api/v1/integrations/...` | Gmail, Calendar, Weather |

### Public

| Method | Path | Description |
|---|---|---|
| GET | `/health` | Service health |
| GET | `/health/db` | Database health |
| GET | `/api/v1/integrations/google/callback` | OAuth2 callback (browser) |

## Security

See [`backend/SECURITY_NOTES.md`](backend/SECURITY_NOTES.md) for a full list of security decisions, remaining risks, and production requirements.

**Key points:**
- JWT access tokens (1 hour) + refresh tokens (30 days, hashed with SHA-256 in DB)
- Passwords hashed with bcrypt (cost 12)
- OAuth tokens encrypted at rest with AES-256-GCM
- Android tokens stored in `EncryptedSharedPreferences`
- Never set `JWT_SECRET` in source code — use env vars

## Running tests

```bash
# Backend unit tests (no database needed)
cd backend
go test ./...
```

Android unit tests: Run from Android Studio or `./gradlew test`.

## Deployment

See [`DEPLOYMENT.md`](DEPLOYMENT.md) for full instructions.

**Recommended stack:**
- **Backend hosting** — [Render](https://render.com) (free tier, Go native, HTTPS included). A `render.yaml` is included at the repo root.
- **Database** — [Neon](https://neon.tech) (free tier, serverless PostgreSQL, always-on)

**Quick start:**
1. Run migrations 001–005 against your Neon database
2. Connect your GitHub repo to Render; it reads `render.yaml` automatically
3. Set all required environment variables in Render's dashboard (see `DEPLOYMENT.md` Section 3)
4. Push to `main` to trigger a deploy
5. Verify: `curl https://your-service.onrender.com/health`

**Required secrets (never commit these):**
```
DATABASE_URL      — Neon connection string
JWT_SECRET        — openssl rand -hex 32
GEMINI_API_KEY    — from Google AI Studio (backend only)
TOKEN_ENCRYPTION_KEY — openssl rand -base64 32
```

**Before production:**
1. Set `APP_ENV=production` (triggers startup validation — missing secrets abort the server)
2. Backend is served via HTTPS automatically on Render
3. Register your production `GOOGLE_REDIRECT_URL` in Google Cloud Console if using integrations

## Tech stack

| Layer | Technology |
|---|---|
| Android UI | Jetpack Compose, Material 3 |
| Android arch | MVVM, Kotlin Coroutines, StateFlow, Hilt |
| Android storage | Room (tasks/reminders/routines), DataStore (preferences), EncryptedSharedPreferences (tokens) |
| Android networking | Retrofit + OkHttp + auth interceptor |
| Backend language | Go 1.27 |
| Backend framework | Gin 1.12 |
| AI | Google Gemini 2.0 Flash |
| Database | PostgreSQL (pgx/v5) |
| Auth | JWT (HS256) + bcrypt |
| Token encryption | AES-256-GCM |
