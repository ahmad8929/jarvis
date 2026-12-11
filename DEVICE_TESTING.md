# DEVICE_TESTING.md — JARVIS Physical Device Testing Checklist

> **Status key:**
> - ✅ PASS — tested on physical device, works as expected
> - ❌ FAIL — tested, broken (details below)
> - 🔲 NOT TESTED — not yet run on device
> - 🚫 BLOCKED — cannot test without a prerequisite (noted)
>
> **Environment for this session:** macOS 25.6.0, Gradle 8.14.3, JDK 17.0.21.1 (Homebrew), Kotlin 2.1.0
> **Target device:** Physical Android (minSdk 26 / Android 8.0+)
> **Build type:** Debug APK

---

## 1. Build

| # | Item | Status | Notes |
|---|------|--------|-------|
| 1.1 | `./gradlew assembleDebug` completes without errors | ✅ PASS | BUILD SUCCESSFUL in 1m 19s |
| 1.2 | APK produced at `app/build/outputs/apk/debug/app-debug.apk` | ✅ PASS | 18 MB |
| 1.3 | `adb install app/build/outputs/apk/debug/app-debug.apk` succeeds | 🔲 NOT TESTED | Requires physical device connected |
| 1.4 | App launches without crash on first open | 🔲 NOT TESTED | |

---

## 2. Authentication

| # | Item | Status | Notes |
|---|------|--------|-------|
| 2.1 | Register screen appears when app has no saved session | 🔲 NOT TESTED | |
| 2.2 | Register with name/email/password succeeds; navigates to home | 🚫 BLOCKED | Requires backend running with `DATABASE_URL` and `JWT_SECRET` set |
| 2.3 | Login with valid credentials returns JWT and navigates to home | 🚫 BLOCKED | Same as 2.2 |
| 2.4 | Login with wrong password shows error message | 🚫 BLOCKED | Same as 2.2 |
| 2.5 | Access token stored in `EncryptedSharedPreferences` (not plaintext) | 🔲 NOT TESTED | Verify via `adb shell run-as com.jarvis.app cat shared_prefs/jarvis_auth.xml` — values must be ciphertext |
| 2.6 | Refresh token stored in `EncryptedSharedPreferences` | 🔲 NOT TESTED | Same as 2.5 |
| 2.7 | 401 response triggers token refresh + request retry (silent) | 🚫 BLOCKED | Requires backend + expired-but-valid refresh token |
| 2.8 | Logout clears all stored tokens; navigates to login screen | 🚫 BLOCKED | Requires backend |
| 2.9 | Killed-and-relaunched app restores session without re-login | 🔲 NOT TESTED | |

---

## 3. Home Screen & AI Chat

| # | Item | Status | Notes |
|---|------|--------|-------|
| 3.1 | Home screen loads without crash | 🔲 NOT TESTED | |
| 3.2 | Sending a chat message reaches backend and returns AI response | 🚫 BLOCKED | Requires backend + `GEMINI_API_KEY` |
| 3.3 | Conversation history persists after app restart (Room DB) | 🔲 NOT TESTED | |
| 3.4 | No `user_id` sent in chat request body (confirmed by HTTP log) | 🔲 NOT TESTED | Check OkHttp log in Logcat |
| 3.5 | 503 from backend (no Gemini key) shows user-visible error, no crash | 🚫 BLOCKED | Requires backend without `GEMINI_API_KEY` |

---

## 4. Memory

| # | Item | Status | Notes |
|---|------|--------|-------|
| 4.1 | Memory list screen loads | 🔲 NOT TESTED | |
| 4.2 | Create memory — appears in list | 🚫 BLOCKED | Requires backend + DB |
| 4.3 | Delete memory — removed from list | 🚫 BLOCKED | Requires backend + DB |
| 4.4 | No `user_id` in create memory request body | 🔲 NOT TESTED | Check OkHttp log |

---

## 5. Reminders (Local — no backend dependency)

| # | Item | Status | Notes |
|---|------|--------|-------|
| 5.1 | Create reminder — saved to Room DB | 🔲 NOT TESTED | |
| 5.2 | Reminder fires at scheduled time (AlarmManager) | 🔲 NOT TESTED | **Cannot claim reliability without physical device test.** AlarmManager behaviour varies by manufacturer and battery optimisation settings. |
| 5.3 | Reminder fires after app is killed | 🔲 NOT TESTED | Test: create reminder 2 min ahead, force-stop app, wait |
| 5.4 | Reminder fires after device reboot (`BOOT_COMPLETED` receiver) | 🔲 NOT TESTED | Test: create reminder, reboot device, wait |
| 5.5 | Notification tap navigates to reminder detail | 🔲 NOT TESTED | |
| 5.6 | Reminder works with device in Doze mode | 🔲 NOT TESTED | Requires `setExactAndAllowWhileIdle` and testing with `adb shell dumpsys deviceidle force-idle` |

---

## 6. Briefings (AlarmManager + Backend)

| # | Item | Status | Notes |
|---|------|--------|-------|
| 6.1 | Morning briefing alarm fires at configured time | 🔲 NOT TESTED | |
| 6.2 | Briefing fetches data from backend and plays TTS | 🚫 BLOCKED | Requires backend + Gemini |
| 6.3 | Briefing degrades gracefully when backend offline | 🔲 NOT TESTED | Should show/play local fallback |

---

## 7. Integrations (Google OAuth / Weather)

| # | Item | Status | Notes |
|---|------|--------|-------|
| 7.1 | Integration list screen loads | 🔲 NOT TESTED | |
| 7.2 | "Connect Google" opens browser OAuth flow | 🚫 BLOCKED | Requires `GOOGLE_CLIENT_ID` on backend |
| 7.3 | OAuth callback returns to app; integration marked connected | 🚫 BLOCKED | Requires backend + Google OAuth |
| 7.4 | Weather city set; weather data appears in briefing | 🚫 BLOCKED | Requires `WEATHER_API_KEY` on backend |
| 7.5 | No `user_id` in connect/disconnect/setWeatherCity requests | 🔲 NOT TESTED | Check OkHttp log |

---

## 8. Security Spot-Checks

| # | Item | Status | Notes |
|---|------|--------|-------|
| 8.1 | Gemini API key absent from APK (`strings app-debug.apk \| grep -i AIza`) | 🔲 NOT TESTED | Key must live only on backend |
| 8.2 | No plaintext tokens in Logcat at `Log.d/i/w/e` level | 🔲 NOT TESTED | Run `adb logcat \| grep -i token` during login |
| 8.3 | `EncryptedSharedPreferences` file is encrypted on disk | 🔲 NOT TESTED | See 2.5 |
| 8.4 | Backend rejects unauthenticated requests with 401 | 🚫 BLOCKED | Requires backend with `JWT_SECRET` set |
| 8.5 | `DevUserFallback` panics on startup if `APP_ENV=production` | 🔲 NOT TESTED | Backend-side: set `APP_ENV=production` without `JWT_SECRET` and confirm fatal log |

---

## 9. Backend Startup Validation

| # | Item | Status | Notes |
|---|------|--------|-------|
| 9.1 | Backend starts and logs service status (DB / Gemini / JWT / integrations) | 🔲 NOT TESTED | Run `go run ./cmd/server` and read startup log |
| 9.2 | With `APP_ENV=production` + all required vars → starts cleanly | 🚫 BLOCKED | Requires real `JWT_SECRET`, `DATABASE_URL`, `GEMINI_API_KEY`, `TOKEN_ENCRYPTION_KEY` |
| 9.3 | With `APP_ENV=production` + missing `JWT_SECRET` → fatal at startup | 🔲 NOT TESTED | Should print `FATAL: missing required production environment variables: [JWT_SECRET]` |

---

## Prerequisites Before Testing

Before the BLOCKED items above can be tested, the following must be in place:

1. **Backend running locally** — copy `backend/.env.example` to `backend/.env`, fill in real values
2. **PostgreSQL instance** — run migrations in `backend/database/migrations/` in order (001–005)
3. **`JWT_SECRET`** — generate: `openssl rand -hex 32`
4. **`TOKEN_ENCRYPTION_KEY`** — generate: `openssl rand -hex 32` (must be exactly 32 bytes)
5. **`GEMINI_API_KEY`** — from Google AI Studio (server-side only, never in Android)
6. **Android device** connected via USB with `adb devices` showing it
7. **Device network** pointed at the machine running the backend (use the machine's LAN IP, not `localhost`)
8. Update `BACKEND_BASE_URL` in [android/app/build.gradle.kts](android/app/build.gradle.kts) — the default `http://10.0.2.2:8080/` works in the emulator only. For a physical device change it to `http://<LAN_IP>:8080/` where `<LAN_IP>` is the IP of the machine running the backend (find it with `ifconfig | grep "inet "`).

---

## How to Build & Install

```bash
# From android/

# 1. Create local.properties (not committed to git)
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

# 2. Use JDK 17 (Android Studio's JDK 25 is not compatible with Gradle Kotlin DSL)
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export PATH=$JAVA_HOME/bin:$PATH
./gradlew assembleDebug

# Install to connected device
adb install app/build/outputs/apk/debug/app-debug.apk

# Stream logs
adb logcat -s JARVIS,OkHttp
```

---

*Last updated: 2026-12-10. All items marked NOT TESTED or BLOCKED have not been verified on physical hardware.*
