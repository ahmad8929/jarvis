package model

import "time"

// Task, Reminder, Routine match the PostgreSQL schema in 003_tasks.sql.
type Task struct {
	ID          string     `json:"id"`
	UserID      string     `json:"user_id"`
	Title       string     `json:"title"`
	Description *string    `json:"description,omitempty"`
	Status      string     `json:"status"`
	Priority    string     `json:"priority"`
	DueAt       *time.Time `json:"due_at,omitempty"`
	CreatedAt   time.Time  `json:"created_at"`
	UpdatedAt   time.Time  `json:"updated_at"`
}

type Reminder struct {
	ID            string     `json:"id"`
	UserID        string     `json:"user_id"`
	Title         string     `json:"title"`
	Description   *string    `json:"description,omitempty"`
	ScheduledAt   time.Time  `json:"scheduled_at"`
	Status        string     `json:"status"`
	RelatedTaskID *string    `json:"related_task_id,omitempty"`
	CreatedAt     time.Time  `json:"created_at"`
	UpdatedAt     time.Time  `json:"updated_at"`
}

type Routine struct {
	ID             string    `json:"id"`
	UserID         string    `json:"user_id"`
	Title          string    `json:"title"`
	Description    *string   `json:"description,omitempty"`
	RecurrenceRule string    `json:"recurrence_rule"`
	ScheduledTime  string    `json:"scheduled_time"`
	IsEnabled      bool      `json:"is_enabled"`
	CreatedAt      time.Time `json:"created_at"`
	UpdatedAt      time.Time `json:"updated_at"`
}

// ── Intent / action types ────────────────────────────────────────────────────

type ActionType string

const (
	// Task / reminder / routine
	ActionCreateTask       ActionType = "CREATE_TASK"
	ActionCreateReminder   ActionType = "CREATE_REMINDER"
	ActionCreateRoutine    ActionType = "CREATE_ROUTINE"
	ActionListTasks        ActionType = "LIST_TASKS"
	ActionListReminders    ActionType = "LIST_REMINDERS"
	ActionCompleteTask     ActionType = "COMPLETE_TASK"
	ActionPostponeReminder ActionType = "POSTPONE_REMINDER"
	ActionCancelReminder   ActionType = "CANCEL_REMINDER"
	ActionUpdateTask       ActionType = "UPDATE_TASK"

	// Device controls (executed locally on Android)
	ActionOpenApp             ActionType = "OPEN_APP"
	ActionGetBatteryStatus    ActionType = "GET_BATTERY_STATUS"
	ActionFlashlightOn        ActionType = "FLASHLIGHT_ON"
	ActionFlashlightOff       ActionType = "FLASHLIGHT_OFF"
	ActionGetFlashlightStatus ActionType = "GET_FLASHLIGHT_STATUS"
	ActionGetMediaVolume      ActionType = "GET_MEDIA_VOLUME"
	ActionSetMediaVolume      ActionType = "SET_MEDIA_VOLUME"
	ActionIncreaseMediaVolume ActionType = "INCREASE_MEDIA_VOLUME"
	ActionDecreaseMediaVolume ActionType = "DECREASE_MEDIA_VOLUME"
	ActionGetConnectivity     ActionType = "GET_CONNECTIVITY_STATUS"
	ActionOpenSystemSettings  ActionType = "OPEN_SYSTEM_SETTINGS"

	// Integration actions (executed server-side)
	ActionGetWeather         ActionType = "GET_WEATHER"
	ActionGetUnreadEmails    ActionType = "GET_UNREAD_EMAILS"
	ActionListRecentEmails   ActionType = "LIST_RECENT_EMAILS"
	ActionSearchEmails       ActionType = "SEARCH_EMAILS"
	ActionReadEmail          ActionType = "READ_EMAIL"
	ActionSummarizeEmail     ActionType = "SUMMARIZE_EMAIL"
	ActionGetCalendarEvents  ActionType = "GET_CALENDAR_EVENTS"
	ActionGetNextMeeting     ActionType = "GET_NEXT_MEETING"
)

// ActionResponse is the structured intent returned by Gemini.
type ActionResponse struct {
	Type                  ActionType     `json:"type"`
	Data                  map[string]any `json:"data"`
	ClarificationNeeded   bool           `json:"clarification_needed"`
	ClarificationQuestion *string        `json:"clarification_question,omitempty"`
}
