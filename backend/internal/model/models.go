package model

import "time"

type User struct {
	ID        string     `json:"id"`
	Name      string     `json:"name"`
	Email     *string    `json:"email,omitempty"`
	CreatedAt time.Time  `json:"created_at"`
	UpdatedAt time.Time  `json:"updated_at"`
}

type Conversation struct {
	ID        string    `json:"id"`
	UserID    string    `json:"user_id"`
	Title     string    `json:"title"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

type Message struct {
	ID             string    `json:"id"`
	ConversationID string    `json:"conversation_id"`
	Role           string    `json:"role"`
	Content        string    `json:"content"`
	CreatedAt      time.Time `json:"created_at"`
}

// Request/response types for conversation management

type CreateConversationRequest struct {
	// UserID is set by the server from the JWT claims — ignored if present in the request body.
	UserID string `json:"user_id"`
	Title  string `json:"title"`
}

type CreateMessageRequest struct {
	Role    string `json:"role"    binding:"required,oneof=user assistant system"`
	Content string `json:"content" binding:"required"`
}

// Request/response types for AI chat

type ChatAIRequest struct {
	ConversationID string `json:"conversation_id" binding:"required"`
	// UserID is set by the server from the JWT claims — ignored if present in the request body.
	UserID  string `json:"user_id"`
	Message string `json:"message" binding:"required"`
	// UserTimezone is the IANA timezone name from the client (e.g. "Asia/Karachi").
	UserTimezone string `json:"user_timezone"`
	// LocalContext is an optional Android-side task/reminder summary injected into
	// the Gemini prompt for context-aware answers. It is never saved to the DB.
	LocalContext string `json:"local_context"`
}

type MessageInfo struct {
	ID      string `json:"id"`
	Content string `json:"content"`
}

type ChatAIResponse struct {
	ConversationID   string          `json:"conversation_id"`
	UserMessage      MessageInfo     `json:"user_message"`
	AssistantMessage MessageInfo     `json:"assistant_message"`
	// Action is non-nil when Gemini detected a task/reminder intent.
	// Android uses this to execute the action locally.
	Action *ActionResponse `json:"action,omitempty"`
}
