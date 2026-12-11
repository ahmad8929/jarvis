# DEPLOYMENT.md — JARVIS Backend Deployment Guide

## Hosting recommendation: Render

**Why Render:**
- Free tier supports one always-on web service (750 hours/month, one service runs indefinitely)
- Native Go support — no Dockerfile needed
- Environment variables set in dashboard (never in code)
- Automatic deploy from GitHub push
- Built-in HTTPS on `*.onrender.com`
- Free tier sleeps after 15 minutes of inactivity on the _free_ plan. The _starter_ plan ($7/month) keeps it always-on. For personal use the free tier is fine if you can tolerate a ~30 second cold start.

**Database: Neon (free tier)**
- Serverless PostgreSQL
- Free tier: 0.5 GB storage, ~10 max connections
- Always available (no sleeping)

---

## Pre-deployment checklist

Before deploying, generate all required secrets locally:

```bash
# JWT signing key (keep secret, never commit)
openssl rand -hex 32

# Token encryption key for OAuth tokens at rest
openssl rand -base64 32

# (Optional) check Go builds cleanly from the backend directory
cd backend && go build ./cmd/server/ && go test ./... && go vet ./...
```

---

## 1. Set up Neon PostgreSQL

1. Create a free account at [neon.tech](https://neon.tech)
2. Create a new project named `jarvis`
3. Copy the **Connection string** from the dashboard (looks like `postgres://user:pass@host.neon.tech/neondb?sslmode=require`)
4. Run the migrations in order (from `backend/`):

```bash
export DATABASE_URL="postgres://user:pass@host.neon.tech/neondb?sslmode=require"

psql "$DATABASE_URL" -f database/migrations/001_initial.sql
psql "$DATABASE_URL" -f database/migrations/002_memories.sql
psql "$DATABASE_URL" -f database/migrations/003_tasks.sql
psql "$DATABASE_URL" -f database/migrations/004_integrations.sql
psql "$DATABASE_URL" -f database/migrations/005_auth.sql
```

All migrations use `IF NOT EXISTS` — safe to re-run.

5. Verify:
```bash
psql "$DATABASE_URL" -c "\dt"
# Should show: users, conversations, messages, memories, tasks, reminders, routines, integrations, refresh_tokens
```

---

## 2. Deploy to Render

### Option A: Deploy via dashboard (recommended first time)

1. Push your code to GitHub (the repo must include this project root with `render.yaml`)
2. Go to [render.com](https://render.com) and create an account
3. Click **New** → **Web Service**
4. Connect your GitHub repository
5. Render detects `render.yaml` automatically; review and confirm the settings
6. Set environment variables in the **Environment** tab (see Section 3 below)
7. Click **Create Web Service**
8. Wait for the build to complete (~2–3 minutes)
9. Visit `https://jarvis-backend.onrender.com/health` — should return `{"status":"ok","service":"jarvis-backend"}`

### Option B: Deploy via render.yaml (IaC)

The `render.yaml` at the repo root defines the service. After connecting your repo in the Render dashboard once, subsequent pushes to `main` auto-deploy.

---

## 3. Environment variables to set in Render dashboard

Navigate to your service → **Environment** tab. Set all of the following:

### Required (service won't start in production without these)

| Variable | Description | How to generate |
|---|---|---|
| `APP_ENV` | Must be `production` | Set to literal `production` |
| `DATABASE_URL` | Neon connection string | Copy from Neon dashboard |
| `JWT_SECRET` | JWT signing key | `openssl rand -hex 32` |
| `GEMINI_API_KEY` | Google Gemini API key | [aistudio.google.com/apikey](https://aistudio.google.com/apikey) |
| `TOKEN_ENCRYPTION_KEY` | OAuth token encryption | `openssl rand -base64 32` |

> `PORT` is set automatically by Render — do not set it manually.

### Optional (integrations)

| Variable | Description |
|---|---|
| `GOOGLE_CLIENT_ID` | Google OAuth client ID |
| `GOOGLE_CLIENT_SECRET` | Google OAuth client secret |
| `GOOGLE_REDIRECT_URL` | `https://jarvis-backend.onrender.com/api/v1/integrations/google/callback` |
| `WEATHER_API_KEY` | OpenWeatherMap API key |
| `ALLOWED_ORIGINS` | Comma-separated CORS origins (mobile apps don't need this) |

---

## 4. Configure Google OAuth (optional — Gmail / Calendar integrations)

Skip this section if you are not using Gmail or Calendar integrations.

1. Go to [Google Cloud Console](https://console.cloud.google.com/) → **APIs & Services** → **Credentials**
2. Create an **OAuth 2.0 Client ID** → Application type: **Web application**
3. Under **Authorized redirect URIs**, add:
   ```
   https://jarvis-backend.onrender.com/api/v1/integrations/google/callback
   ```
   (Replace `jarvis-backend` with your actual Render service name if different)
4. Copy the **Client ID** and **Client Secret** into Render's environment variables
5. Set `GOOGLE_REDIRECT_URL` to the exact URI above (must match exactly)
6. Enable the APIs you need:
   - **Gmail API** → [console.cloud.google.com/apis/library/gmail.googleapis.com](https://console.cloud.google.com/apis/library/gmail.googleapis.com)
   - **Google Calendar API** → [console.cloud.google.com/apis/library/calendar-json.googleapis.com](https://console.cloud.google.com/apis/library/calendar-json.googleapis.com)

> Google does not redirect to HTTP in production OAuth flows — HTTPS is required. Render provides HTTPS automatically.

---

## 5. Configure Android for production

The Android app reads the backend URL from `BuildConfig.BACKEND_BASE_URL`, which is set at build time:

| Build type | Default URL | How to override |
|---|---|---|
| `debug` | `http://10.0.2.2:8080/` (emulator) | Add `BACKEND_BASE_URL=http://192.168.x.x:8080/` to `android/local.properties` for a physical device on the same LAN |
| `release` | `https://jarvis-backend.onrender.com/` | Add `BACKEND_BASE_URL=https://your-url.onrender.com/` to `android/local.properties`, or pass `-PBACKEND_BASE_URL=...` to Gradle |

To build a release APK pointing at your deployed backend:

```bash
# In android/local.properties (not committed to git):
BACKEND_BASE_URL=https://your-service-name.onrender.com/

# Then build:
cd android
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export PATH=$JAVA_HOME/bin:$PATH
./gradlew assembleRelease
```

---

## 6. Health checks

| Endpoint | Expected response |
|---|---|
| `GET /health` | `{"status":"ok","service":"jarvis-backend"}` |
| `GET /health/db` | `{"status":"ok"}` |

Render uses `/health` for its built-in health check (configured in `render.yaml`).

---

## 7. Verify the deployment

```bash
export BASE=https://jarvis-backend.onrender.com

# 1. Health
curl "$BASE/health"

# 2. Database health
curl "$BASE/health/db"

# 3. Register a user
curl -X POST "$BASE/api/v1/auth/register" \
  -H "Content-Type: application/json" \
  -d '{"name":"Test","email":"test@example.com","password":"password123"}'

# 4. Login
curl -X POST "$BASE/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"password123"}'
# → {"user":{...},"tokens":{"access_token":"...","refresh_token":"...",...}}
```

---

## 8. Maintenance

### Prune expired refresh tokens

Expired refresh tokens accumulate in the `refresh_tokens` table. Run periodically:

```bash
psql "$DATABASE_URL" -c "DELETE FROM refresh_tokens WHERE expires_at < NOW();"
```

### Rotate `JWT_SECRET`

Rotating `JWT_SECRET` invalidates **all existing sessions**. All logged-in users are logged out automatically on their next request (they'll get a 401 and be prompted to log in again). Set the new value in Render's Environment tab and redeploy.

### Rotate `TOKEN_ENCRYPTION_KEY`

See `backend/SECURITY_NOTES.md` — Section 3 for the rotation procedure. This requires re-encrypting all stored OAuth tokens; there is no automated tooling.

---

## 9. Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| `/health` returns 503 | Service crashed on startup | Check Render logs: missing env var |
| `/health/db` returns 503 | Database unreachable | Check `DATABASE_URL`; verify Neon project is active |
| `FATAL: missing required production environment variables` in logs | `APP_ENV=production` but a required var is unset | Set the listed variables in Render dashboard |
| 401 on all API calls | `JWT_SECRET` changed | Re-login to get new tokens |
| OAuth redirect fails | `GOOGLE_REDIRECT_URL` doesn't match Cloud Console | Ensure exact match including trailing slash |
| Cold start delay (~30s) | Render free tier sleeps after 15 min inactivity | Expected behavior; use Starter plan to avoid |

---

## 10. What is NOT deployed automatically

- Database migrations — must be run manually against Neon using `psql`
- Google OAuth — credentials must be configured manually in both Google Cloud Console and Render
- Android release signing — not set up; debug builds are unsigned

---

*Last updated: 2026-12-10*
