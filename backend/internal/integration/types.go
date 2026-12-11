package integration

import "time"

// Provider identifiers.
const (
	ProviderGmail    = "gmail"
	ProviderCalendar = "google_calendar"
	ProviderWeather  = "weather"
)

// Status values stored in the integrations table.
const (
	StatusConnected    = "connected"
	StatusDisconnected = "disconnected"
	StatusError        = "error"
)

// Integration is the DB record for a user's integration with one provider.
type Integration struct {
	ID               string
	UserID           string
	Provider         string
	Status           string
	AccessTokenEnc   *string
	RefreshTokenEnc  *string
	ExpiresAt        *time.Time
	Scopes           *string
	OAuthState       *string
	Config           map[string]any
	LastError        *string
	CreatedAt        time.Time
	UpdatedAt        time.Time
}

// StatusResponse is the public-facing status of one integration (no tokens).
type StatusResponse struct {
	Provider  string         `json:"provider"`
	Status    string         `json:"status"`
	Scopes    []string       `json:"scopes,omitempty"`
	Config    map[string]any `json:"config,omitempty"`
	LastError *string        `json:"last_error,omitempty"`
}

// AuthURLResponse is returned when the client requests a Google OAuth URL.
type AuthURLResponse struct {
	URL string `json:"url"`
}
