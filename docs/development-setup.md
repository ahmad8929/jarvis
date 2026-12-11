# JARVIS — Development Setup

## Prerequisites

| Tool | Version | Install |
|------|---------|---------|
| Go | 1.27+ | `brew install go` |
| JDK 17 | 17.0.21 | `brew install openjdk@17` |
| Android Studio | 2026.2+ | `brew install --cask android-studio` |
| Android SDK | 35 | Via Android Studio Setup Wizard |
| Git | Any | Pre-installed on macOS |

## Shell environment

Add to `~/.zshrc` (already done by setup):

```zsh
export JAVA_HOME="/opt/homebrew/opt/openjdk@17"
export PATH="$JAVA_HOME/bin:$PATH"
export PATH="$PATH:/opt/homebrew/bin"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$PATH:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin"
```

Then: `source ~/.zshrc`

---

## Go backend

### 1. Create Neon PostgreSQL database

1. Go to https://neon.tech and create a free account.
2. Create a new project → name it `jarvis`.
3. Copy the connection string from the dashboard. It looks like:
   ```
   postgres://user:password@ep-xxx.us-east-2.aws.neon.tech/jarvis?sslmode=require
   ```

### 2. Configure environment

```bash
cd backend
cp .env.example .env
# Edit .env and paste your DATABASE_URL
```

Never commit `.env`.

### 3. Run database migration

Connect to your Neon database and run the migration SQL once:

```bash
# Using psql (install with: brew install libpq)
psql "$DATABASE_URL" -f database/migrations/001_initial.sql
```

Or paste the contents of `database/migrations/001_initial.sql` directly into the Neon SQL editor in the browser.

### 4. Start the backend

```bash
cd backend
source .env   # or: export $(cat .env | xargs)
go run ./cmd/server/
```

The server starts on port 8080 (or `$PORT`).

### 5. Test the APIs

```bash
# Health
curl http://localhost:8080/health

# Database health
curl http://localhost:8080/health/db

# Create a conversation
curl -X POST http://localhost:8080/api/v1/conversations \
  -H "Content-Type: application/json" \
  -d '{"user_id":"<any-uuid>","title":"My first conversation"}'

# List conversations
curl "http://localhost:8080/api/v1/conversations?user_id=<uuid>"

# Add a message
curl -X POST http://localhost:8080/api/v1/conversations/<conv-id>/messages \
  -H "Content-Type: application/json" \
  -d '{"role":"user","content":"Hello JARVIS"}'

# Get messages
curl http://localhost:8080/api/v1/conversations/<conv-id>/messages

# Legacy chat test (Step 1 — Android compatibility)
curl -X POST http://localhost:8080/api/v1/chat/test \
  -H "Content-Type: application/json" \
  -d '{"message":"Hello"}'
```

---

## Android app

Open `android/` in Android Studio. The backend URL is `http://10.0.2.2:8080/` for the emulator.

For a physical device on the same Wi-Fi, replace with your Mac's local IP (`ipconfig getifaddr en0`).

---

## Running both together

Terminal 1 — backend:
```bash
cd backend && go run ./cmd/server/
```

Terminal 2 — Android: use the Run button in Android Studio (Shift+F10).
