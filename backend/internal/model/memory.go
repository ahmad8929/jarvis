package model

import "time"

// Valid category and source values — kept as constants to avoid magic strings.
var ValidMemoryCategories = map[string]bool{
	"profile": true, "preference": true, "routine": true,
	"project": true, "instruction": true, "other": true,
}

var ValidMemorySources = map[string]bool{
	"explicit": true, "inferred": true,
}

type Memory struct {
	ID          string     `json:"id"`
	UserID      string     `json:"user_id"`
	Category    string     `json:"category"`
	MemoryKey   string     `json:"memory_key"`
	MemoryValue string     `json:"memory_value"`
	Source      string     `json:"source"`
	Confidence  *float64   `json:"confidence,omitempty"`
	IsActive    bool       `json:"is_active"`
	CreatedAt   time.Time  `json:"created_at"`
	UpdatedAt   time.Time  `json:"updated_at"`
	LastUsedAt  *time.Time `json:"last_used_at,omitempty"`
}

type CreateMemoryRequest struct {
	// UserID is set by the server from the JWT claims — ignored if present in the request body.
	UserID      string   `json:"user_id"`
	Category    string   `json:"category"     binding:"required"`
	MemoryKey   string   `json:"memory_key"   binding:"required"`
	MemoryValue string   `json:"memory_value" binding:"required"`
	Source      string   `json:"source"`
	Confidence  *float64 `json:"confidence"`
}

type UpdateMemoryRequest struct {
	Category    *string  `json:"category"`
	MemoryValue *string  `json:"memory_value"`
	IsActive    *bool    `json:"is_active"`
	Confidence  *float64 `json:"confidence"`
}
