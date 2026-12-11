# JARVIS — Implementation Roadmap

## Step 1 — Foundation ✅ (current)
- Monorepo structure
- Go backend: `/health`, `/api/v1/chat/test`
- Android: Compose home screen, chat UI, Retrofit networking
- Android → Backend communication verified

## Step 2 — Gemini AI Integration
- Add Gemini API client to Go backend
- Replace `/chat/test` with real `/chat` endpoint
- Stream responses from Gemini to Android
- Handle errors and rate limits

## Step 3 — PostgreSQL + Long-term Memory
- Provision Neon PostgreSQL database
- Design conversation history schema
- Store and retrieve messages per user/session
- Context injection into Gemini prompts

## Step 4 — Android Local Database (Room)
- Room schema for local messages and tasks
- Offline-first architecture: sync when online
- Local task and reminder entities

## Step 5 — Voice Interaction
- Android SpeechRecognizer integration
- Text-to-speech for JARVIS responses
- Wake word detection (research phase)

## Step 6 — Reminders and Tasks
- Reminder engine with AlarmManager
- Task CRUD with Room
- Push notifications for reminders
- Backend sync for cross-device tasks

## Step 7 — Production Deployment
- Render deployment for Go backend
- Environment-based config for all secrets
- HTTPS enforcement
- Basic auth/token system

## Step 8 — Android Phone Integrations
- Calendar read access
- Contacts read access
- Notification listener (for summaries)
- Accessibility service (optional, later)
