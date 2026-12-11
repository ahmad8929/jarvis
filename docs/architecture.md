# JARVIS — Architecture

## System overview

```
Android App (Kotlin + Compose)
        │
        │  HTTPS REST/JSON
        ▼
Go Backend (Gin)
        ├── Neon PostgreSQL     (Step 2 ✅)
        ├── Gemini API          (Step 3)
        └── Long-term memory    (Step 3)
```

## Backend package structure

```
backend/
├── cmd/server/         Entry point, server lifecycle, DB init
├── config/             Environment-based configuration
├── database/           Connection pool (pgx), ping, close
│   └── migrations/     SQL migration files (run once manually)
├── internal/
│   ├── handler/        HTTP request/response layer
│   ├── model/          Shared data types and request structs
│   ├── repository/     Database query functions
│   └── service/        Business logic between handler and repository
├── middleware/          Logger, CORS
└── routes/             Route registration with dependency wiring
```

### Layer responsibilities

| Layer | Rule |
|-------|------|
| `handler` | Parses HTTP, validates binding, calls service, writes JSON |
| `service` | Business logic only — no HTTP, no SQL |
| `repository` | SQL queries only — no business logic |
| `model` | Shared structs — no logic |
| `database` | Connection management only |

## Database schema (Step 2)

```
users
  id          UUID PK
  name        TEXT
  email       TEXT UNIQUE (nullable)
  created_at  TIMESTAMPTZ
  updated_at  TIMESTAMPTZ

conversations
  id          UUID PK
  user_id     UUID FK → users.id
  title       TEXT
  created_at  TIMESTAMPTZ
  updated_at  TIMESTAMPTZ

messages
  id               UUID PK
  conversation_id  UUID FK → conversations.id
  role             TEXT  CHECK (user|assistant|system)
  content          TEXT
  created_at       TIMESTAMPTZ
```

## API endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/health` | Backend liveness |
| GET | `/health/db` | Database connectivity |
| POST | `/api/v1/chat/test` | Echo test (Step 1 — Android compat) |
| GET | `/api/v1/conversations?user_id=` | List conversations |
| POST | `/api/v1/conversations` | Create conversation |
| GET | `/api/v1/conversations/:id/messages` | Get messages |
| POST | `/api/v1/conversations/:id/messages` | Save message |

## Graceful DB degradation

The server starts successfully even with no `DATABASE_URL`. When the DB is absent or unreachable:
- `/health` returns 200
- `/health/db` returns 503
- Conversation routes are not registered (return 404)
- `/api/v1/chat/test` still works for Android Step 1

## Android application

| Layer | Responsibility |
|-------|---------------|
| `ui/screens` | Composable screens — pure UI |
| `ui/theme` | Material 3 color scheme, typography |
| `viewmodel` | Screen state, coroutines, calls to API |
| `network/api` | Retrofit interface |
| `network/model` | Request/response data classes |
| `di` | Hilt modules |

**minSdk 26** — covers 95%+ of active devices, full Coroutines/Compose support.

## Networking

| Scenario | Backend URL |
|----------|-------------|
| Android Emulator | `http://10.0.2.2:8080/` |
| Physical device (same Wi-Fi) | `http://<mac-ip>:8080/` |
| Production (future) | `https://your-render-service.onrender.com/` |

## Future components

- Gemini API integration (Step 3)
- Room local database for offline (Step 4)
- Voice recognition / TTS (Step 5)
- Reminder and task engine (Step 6)
- Production deployment on Render (Step 7)
