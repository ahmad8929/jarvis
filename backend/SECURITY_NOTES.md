# Security Notes — JARVIS Backend (Steps 10–12)

## Authentication & production status (Steps 10–12)

| Concern | Status |
|---|---|
| Hardcoded `devUserId` in Android | **Fixed** — removed; auth state from JWT |
| `user_id` accepted from request body | **Fixed** — overridden from JWT claims |
| Protected routes without auth | **Fixed** — `RequireAuth` middleware applied |
| Token refresh race condition | **Fixed** — `sync.Map` mutex per user+provider |
| Password stored in plaintext | **N/A** — bcrypt(cost=12) used from day 1 |
| Auth tokens logged | **Fixed** — `HttpLoggingInterceptor.Level.HEADERS` only |
| `DevUserFallback` in production | **Fixed** — `log.Fatal` if `APP_ENV=production` |
| Missing required env vars in production | **Fixed** — startup validation fails fast |
| DB connection pool size for Neon | **Fixed** — MaxConns reduced to 5 |

## Remaining production requirements

### 1. Set `JWT_SECRET` before any real user data is stored

Without `JWT_SECRET`, the server starts in **dev-fallback mode**: all API
routes are accessible without a token and use the `X-User-ID` header (or the
dev seed UUID). This is **not safe for production**.

```bash
export JWT_SECRET=$(openssl rand -hex 32)
```

### 2. HTTPS in production

Access tokens are Bearer tokens in HTTP headers. Without HTTPS, they are
transmitted in plaintext and can be intercepted. Use a TLS-terminating reverse
proxy (nginx, Caddy, Fly.io, etc.) in front of the backend for any public
deployment.

### 3. Token encryption key rotation

OAuth tokens (Gmail, Calendar) are AES-256-GCM encrypted at rest using
`TOKEN_ENCRYPTION_KEY`. To rotate the key:
1. Query `integrations` for all rows with non-null `access_token_enc`.
2. Decrypt each with the old key.
3. Re-encrypt with the new key.
4. Update the rows.
5. Only then switch the env var.

There is no automated rotation tooling — it must be done manually.

### 4. Google OAuth redirect URL

For production:
- Set `GOOGLE_REDIRECT_URL` to your HTTPS callback URL.
- Register that exact URL in Google Cloud Console → Credentials.
- Google will not redirect to HTTP in production mode.

### 5. Rate limiting

No rate limiting is currently implemented beyond Go's default HTTP server
limits. Add rate limiting middleware before exposing to the public internet.
Consider: `golang.org/x/time/rate` or a Gin-compatible rate-limit middleware.

### 6. Refresh token pruning

Expired refresh tokens accumulate in the `refresh_tokens` table.
Call `UserRepository.PruneExpiredRefreshTokens()` on a periodic schedule
(e.g., nightly via a background goroutine or cron job).

## Token storage in Android

OAuth access and refresh tokens are **never stored in Android**. Only the
JARVIS JWT access/refresh tokens are stored locally, using
`EncryptedSharedPreferences` (AES-256-GCM via Android Keystore).

No token of any kind is logged in release builds.

## Scopes requested from Google

| Provider        | Scope                        | Access |
|---|---|---|
| Gmail           | `gmail.readonly`             | Read emails only — no send, no delete |
| Google Calendar | `calendar.readonly`          | Read events only — no create, no edit |

Write access is intentionally not requested.

## Required environment variables for full functionality

```
DATABASE_URL=...             # PostgreSQL connection string
JWT_SECRET=...               # openssl rand -hex 32
GEMINI_API_KEY=...           # Backend-only; never expose to Android
TOKEN_ENCRYPTION_KEY=...     # openssl rand -base64 32
GOOGLE_CLIENT_ID=...         # Google Cloud Console
GOOGLE_CLIENT_SECRET=...     # Never expose to Android or commit to git
GOOGLE_REDIRECT_URL=...      # Must match registered redirect URI
WEATHER_API_KEY=...          # OpenWeatherMap free tier
```
