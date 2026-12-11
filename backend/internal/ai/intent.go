package ai

import (
	"context"
	"encoding/json"
	"fmt"
	"strings"
	"time"
)

const intentPromptTemplate = `You are an intent classifier for the JARVIS AI assistant running on Android.
Analyze the user message and determine if it is a request to:
1. Create, modify, or query tasks, reminders, or routines.
2. Control or query phone hardware/software (open apps, battery, flashlight, volume, connectivity, settings).
3. Query external integrations (Gmail, Google Calendar, Weather).

%s

User message: %q

If this IS a recognized request, return a JSON object in EXACTLY this format:
{
  "action_type": "<ACTION>",
  "data": { <fields depending on action_type> },
  "clarification_needed": false,
  "clarification_question": null
}

If NOT a recognized request, return exactly: null

═══════════════════════════════════════
TASK / REMINDER / ROUTINE actions:
═══════════════════════════════════════

CREATE_TASK:
  {"title": "string", "description": "string or null", "priority": "low|normal|high", "due_at": "ISO8601 UTC or null"}

CREATE_REMINDER:
  {"title": "string", "description": "string or null", "scheduled_at": "ISO8601 UTC"}

CREATE_ROUTINE:
  {"title": "string", "description": "string or null", "recurrence": "DAILY|WEEKLY|WEEKDAYS|WEEKENDS", "time": "HH:MM"}

LIST_TASKS: {}
LIST_REMINDERS: {}

COMPLETE_TASK:
  {"title_hint": "string — approximate title of the task"}

POSTPONE_REMINDER:
  {"title_hint": "string", "postpone_minutes": number}

CANCEL_REMINDER:
  {"title_hint": "string"}

UPDATE_TASK:
  {"title_hint": "string", "new_status": "pending|completed|cancelled or null", "new_priority": "low|normal|high or null"}

═══════════════════════════════════════
DEVICE CONTROL actions (executed locally on Android):
═══════════════════════════════════════

OPEN_APP:
  {"app_name": "string — name of the app as the user said it, e.g. YouTube, WhatsApp, Chrome"}

GET_BATTERY_STATUS: {}

FLASHLIGHT_ON: {}
FLASHLIGHT_OFF: {}
GET_FLASHLIGHT_STATUS: {}

GET_MEDIA_VOLUME: {}
SET_MEDIA_VOLUME:
  {"percentage": number between 0 and 100}
INCREASE_MEDIA_VOLUME:
  {"steps": number (optional, default 1 — each step is one hardware volume increment)}
DECREASE_MEDIA_VOLUME:
  {"steps": number (optional, default 1)}

GET_CONNECTIVITY_STATUS: {}

OPEN_SYSTEM_SETTINGS:
  {"setting_type": "wifi|bluetooth|location|notifications|display|battery|sound|accessibility|language|date|developer"}

═══════════════════════════════════════
INTEGRATION actions (executed server-side, require prior connection):
═══════════════════════════════════════

GET_WEATHER:
  {"city": "string or null — omit to use the user's saved city"}

GET_UNREAD_EMAILS: {}

LIST_RECENT_EMAILS:
  {"count": number (optional, default 5)}

SEARCH_EMAILS:
  {"query": "Gmail search query string, e.g. 'from:boss@example.com'", "count": number (optional, default 5)}

READ_EMAIL:
  {"message_id": "Gmail message ID string"}

SUMMARIZE_EMAIL:
  {"message_id": "Gmail message ID string"}

GET_CALENDAR_EVENTS:
  {"period": "today|tomorrow", "timezone": "IANA timezone string from user context"}

GET_NEXT_MEETING: {}

═══════════════════════════════════════
RULES:
═══════════════════════════════════════
Reminder timing:
- "remind me in X minutes": scheduled_at = current time + X minutes (UTC ISO8601)
- "remind me at HH:MM": today in user's timezone; if past, use tomorrow
- "remind me later" (no duration): 25 minutes from now
- "remind me tomorrow at HH:MM": next calendar day at that time
- Ambiguous/missing time for CREATE_REMINDER → set clarification_needed=true

Device actions:
- "open [app name]" → OPEN_APP
- "turn on/off flashlight" or "torch on/off" → FLASHLIGHT_ON / FLASHLIGHT_OFF
- "battery" / "battery percentage" / "is my phone charging" → GET_BATTERY_STATUS
- "what's the volume" / "current volume" → GET_MEDIA_VOLUME
- "set volume to X%%" → SET_MEDIA_VOLUME
- "turn up/raise/increase volume" → INCREASE_MEDIA_VOLUME
- "turn down/lower/decrease volume" → DECREASE_MEDIA_VOLUME
- "am I connected" / "do I have internet" / "is wifi on" → GET_CONNECTIVITY_STATUS
- "open wifi/bluetooth/settings" → OPEN_SYSTEM_SETTINGS with appropriate setting_type

Integration actions:
- "weather" / "what's the weather" / "forecast" → GET_WEATHER
- "do I have unread emails" / "unread emails" → GET_UNREAD_EMAILS
- "show my emails" / "latest emails" / "recent emails" → LIST_RECENT_EMAILS
- "emails from [sender]" / "find email" / "search email" → SEARCH_EMAILS with query
- "read email [id]" / "open email" → READ_EMAIL
- "summarize email [id]" / "summarize my latest email" → SUMMARIZE_EMAIL
- "calendar" / "schedule" / "meetings today" / "today's events" → GET_CALENDAR_EVENTS period=today
- "tomorrow's calendar" / "tomorrow's meetings" → GET_CALENDAR_EVENTS period=tomorrow
- "next meeting" / "when is my next meeting" → GET_NEXT_MEETING

General:
- Never invent specific dates.
- Do NOT set clarification_needed just because a description is missing.
- Return ONLY the JSON or the word null — no markdown, no explanation.`

// RawIntentResponse is the raw JSON structure Gemini returns for intent analysis.
type RawIntentResponse struct {
	ActionType            string         `json:"action_type"`
	Data                  map[string]any `json:"data"`
	ClarificationNeeded   bool           `json:"clarification_needed"`
	ClarificationQuestion *string        `json:"clarification_question"`
}

// ExtractIntent analyzes a user message for task/reminder/device/integration intent.
// Returns nil, nil when no intent is detected — not an error.
func (c *Client) ExtractIntent(ctx context.Context, userMessage, userTimezone string) (*RawIntentResponse, error) {
	timeContext := buildTimeContext(userTimezone)
	prompt := fmt.Sprintf(intentPromptTemplate, timeContext, userMessage)

	reqBody := generateRequest{
		Contents: []content{
			{Role: "user", Parts: []part{{Text: prompt}}},
		},
	}

	reply, err := c.callGenerateContent(ctx, reqBody)
	if err != nil {
		return nil, fmt.Errorf("intent extraction: %w", err)
	}

	reply = strings.TrimSpace(reply)
	reply = strings.TrimPrefix(reply, "```json")
	reply = strings.TrimPrefix(reply, "```")
	reply = strings.TrimSuffix(reply, "```")
	reply = strings.TrimSpace(reply)

	if reply == "null" || reply == "" {
		return nil, nil
	}

	var raw RawIntentResponse
	if err := json.Unmarshal([]byte(reply), &raw); err != nil {
		return nil, fmt.Errorf("parse intent response: %w (raw: %.200s)", err, reply)
	}
	if raw.ActionType == "" {
		return nil, nil
	}
	return &raw, nil
}

func buildTimeContext(userTimezone string) string {
	loc := time.UTC
	if userTimezone != "" {
		if l, err := time.LoadLocation(userTimezone); err == nil {
			loc = l
		}
	}
	now := time.Now().In(loc)
	return fmt.Sprintf(
		"Current date/time in user's timezone (%s): %s\nCurrent UTC: %s",
		loc.String(),
		now.Format("2006-01-02 15:04:05 MST"),
		time.Now().UTC().Format(time.RFC3339),
	)
}
