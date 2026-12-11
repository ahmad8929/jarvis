// Package integration orchestrates external provider operations.
package integration

import (
	"context"
	"encoding/base64"
	"fmt"
	"log"
	"strings"
	"sync"
	"time"

	calendarSvc "github.com/ahmad/jarvis/backend/internal/integration/calendar"
	gmailSvc "github.com/ahmad/jarvis/backend/internal/integration/gmail"
	"github.com/ahmad/jarvis/backend/internal/integration/oauth"
	weatherSvc "github.com/ahmad/jarvis/backend/internal/integration/weather"
)

// Service is the entry-point for all integration operations.
type Service struct {
	repo        *Repository
	google      *oauth.GoogleProvider
	gmailSvc    *gmailSvc.Service
	calendarSvc *calendarSvc.Service
	weatherSvc  *weatherSvc.Service
	encKey      []byte

	// refreshMu serialises token-refresh calls per user+provider key so that
	// concurrent requests don't each trigger a refresh and corrupt the stored token.
	refreshMu sync.Map
}

// NewService constructs the integration service.
// encKeyB64 must be a base64-encoded 32-byte AES key (openssl rand -base64 32).
func NewService(repo *Repository, google *oauth.GoogleProvider, weatherAPIKey string, encKeyB64 string) (*Service, error) {
	key, err := base64.StdEncoding.DecodeString(encKeyB64)
	if err != nil || len(key) != 32 {
		return nil, fmt.Errorf("TOKEN_ENCRYPTION_KEY must be a base64-encoded 32-byte key")
	}
	var wSvc *weatherSvc.Service
	if weatherAPIKey != "" {
		wSvc = weatherSvc.NewService(weatherAPIKey)
	}
	return &Service{
		repo:        repo,
		google:      google,
		gmailSvc:    gmailSvc.NewService(),
		calendarSvc: calendarSvc.NewService(),
		weatherSvc:  wSvc,
		encKey:      key,
	}, nil
}

// ── OAuth authorization flow ──────────────────────────────────────────────────

// BeginGoogleAuth creates a pending row and returns the Google authorization URL.
func (s *Service) BeginGoogleAuth(ctx context.Context, userID, provider string, scopes []string) (string, error) {
	state, err := oauth.RandomState()
	if err != nil {
		return "", fmt.Errorf("state generation: %w", err)
	}
	authURL, verifier, err := s.google.BuildAuthURL(state, scopes)
	if err != nil {
		return "", err
	}
	scopeStr := strings.Join(scopes, " ")
	ig := &Integration{
		UserID:   userID,
		Provider: provider,
		Status:   StatusDisconnected,
		Config:   map[string]any{"pkce_verifier": verifier},
		Scopes:   &scopeStr,
	}
	ig.OAuthState = &state
	if err := s.repo.Upsert(ctx, ig); err != nil {
		return "", fmt.Errorf("store auth state: %w", err)
	}
	return authURL, nil
}

// HandleCallback validates the OAuth callback and stores tokens.
// SECURITY: requires a real authentication layer before production use.
// See SECURITY_NOTES.md.
func (s *Service) HandleCallback(ctx context.Context, state, code string) error {
	ig, err := s.repo.GetByState(ctx, state)
	if err != nil {
		return fmt.Errorf("invalid oauth state")
	}
	verifier, _ := ig.Config["pkce_verifier"].(string)
	if verifier == "" {
		return fmt.Errorf("pkce verifier missing from state row")
	}
	result, err := s.google.ExchangeCode(ctx, code, verifier)
	if err != nil {
		s.repo.SetError(ctx, ig.UserID, ig.Provider, err.Error())
		return fmt.Errorf("token exchange: %w", err)
	}
	accessEnc, err := Encrypt(s.encKey, result.AccessToken)
	if err != nil {
		return fmt.Errorf("encrypt access token: %w", err)
	}
	var refreshEnc *string
	if result.RefreshToken != "" {
		enc, err := Encrypt(s.encKey, result.RefreshToken)
		if err != nil {
			return fmt.Errorf("encrypt refresh token: %w", err)
		}
		refreshEnc = &enc
	}
	exp := result.ExpiresAt
	if err := s.repo.UpdateTokens(ctx, ig.UserID, ig.Provider, &accessEnc, refreshEnc, &exp); err != nil {
		return fmt.Errorf("store tokens: %w", err)
	}
	delete(ig.Config, "pkce_verifier")
	ig.OAuthState = nil
	ig.Status = StatusConnected
	_ = s.repo.Upsert(ctx, ig)
	return nil
}

// Disconnect revokes the access token and clears all stored tokens.
func (s *Service) Disconnect(ctx context.Context, userID, provider string) error {
	ig, err := s.repo.GetByUserAndProvider(ctx, userID, provider)
	if err != nil {
		return nil
	}
	if ig.AccessTokenEnc != nil {
		if tok, err := Decrypt(s.encKey, *ig.AccessTokenEnc); err == nil {
			_ = s.google.RevokeToken(ctx, tok)
		}
	}
	return s.repo.Disconnect(ctx, userID, provider)
}

// StatusAll returns the sanitized status of all known integrations for a user.
func (s *Service) StatusAll(ctx context.Context, userID string) ([]StatusResponse, error) {
	integrations, err := s.repo.ListByUser(ctx, userID)
	if err != nil {
		return nil, err
	}
	seen := map[string]bool{}
	result := make([]StatusResponse, 0, 3)
	for _, ig := range integrations {
		seen[ig.Provider] = true
		sr := StatusResponse{Provider: ig.Provider, Status: ig.Status, Config: sanitizeConfig(ig.Config)}
		if ig.Scopes != nil {
			sr.Scopes = strings.Fields(*ig.Scopes)
		}
		if ig.Status == StatusError {
			sr.LastError = ig.LastError
		}
		result = append(result, sr)
	}
	for _, p := range []string{ProviderGmail, ProviderCalendar, ProviderWeather} {
		if !seen[p] {
			result = append(result, StatusResponse{Provider: p, Status: StatusDisconnected})
		}
	}
	return result, nil
}

// SetWeatherCity saves the preferred weather city in the integration config.
func (s *Service) SetWeatherCity(ctx context.Context, userID, city string) error {
	ig := &Integration{
		UserID:   userID,
		Provider: ProviderWeather,
		Status:   StatusConnected,
		Config:   map[string]any{"city": city},
	}
	return s.repo.Upsert(ctx, ig)
}

// ── Action execution ──────────────────────────────────────────────────────────

// ExecuteAction dispatches an integration action and returns a plain-text result.
// Never returns tokens or raw credentials to the caller.
func (s *Service) ExecuteAction(ctx context.Context, userID, actionType string, data map[string]any) (string, error) {
	switch actionType {
	case "GET_WEATHER":
		return s.getWeather(ctx, userID, data)
	case "GET_UNREAD_EMAILS":
		return s.getUnreadEmails(ctx, userID)
	case "LIST_RECENT_EMAILS":
		return s.listEmails(ctx, userID, "", intOrDefault(data, "count", 5))
	case "SEARCH_EMAILS":
		q, _ := data["query"].(string)
		return s.listEmails(ctx, userID, q, intOrDefault(data, "count", 5))
	case "READ_EMAIL", "SUMMARIZE_EMAIL":
		id, _ := data["message_id"].(string)
		return s.readEmail(ctx, userID, id)
	case "GET_CALENDAR_EVENTS":
		return s.getCalendarEvents(ctx, userID, data)
	case "GET_NEXT_MEETING":
		return s.getNextMeeting(ctx, userID)
	}
	return "", fmt.Errorf("unknown integration action: %s", actionType)
}

// ── private per-provider methods ──────────────────────────────────────────────

func (s *Service) getWeather(ctx context.Context, userID string, data map[string]any) (string, error) {
	if s.weatherSvc == nil {
		return "", fmt.Errorf("WEATHER_API_KEY not configured")
	}
	city, _ := data["city"].(string)
	if city == "" {
		if ig, err := s.repo.GetByUserAndProvider(ctx, userID, ProviderWeather); err == nil {
			city, _ = ig.Config["city"].(string)
		}
	}
	if city == "" {
		return "", fmt.Errorf("no city specified and no default city saved")
	}
	current, err := s.weatherSvc.GetCurrent(ctx, city)
	if err != nil {
		return "", err
	}
	sb := &strings.Builder{}
	fmt.Fprintf(sb, "Weather in %s, %s: %s. Temp: %.1f°C (feels like %.1f°C). Humidity: %d%%. Wind: %.1f km/h.\n",
		current.City, current.Country, current.Description,
		current.TempC, current.FeelsLikeC, current.Humidity, current.WindKph)
	forecast, _ := s.weatherSvc.GetForecast(ctx, city, 8)
	if len(forecast) > 0 {
		sb.WriteString("Forecast (next 24h):\n")
		for _, f := range forecast {
			rain := ""
			if f.RainMM > 0 {
				rain = fmt.Sprintf(", rain %.1fmm", f.RainMM)
			}
			fmt.Fprintf(sb, "  %s UTC: %s, %.1f°C%s\n",
				f.TimeUTC.Format("15:04"), f.Description, f.TempC, rain)
		}
	}
	return sb.String(), nil
}

func (s *Service) getUnreadEmails(ctx context.Context, userID string) (string, error) {
	accessToken, err := s.validAccessToken(ctx, userID, ProviderGmail)
	if err != nil {
		return "", err
	}
	count, err := s.gmailSvc.GetUnreadCount(ctx, accessToken)
	if err != nil {
		return s.handleTokenError(ctx, err, userID, ProviderGmail)
	}
	return fmt.Sprintf("You have %d unread email(s) in your inbox.", count), nil
}

func (s *Service) listEmails(ctx context.Context, userID, query string, n int) (string, error) {
	accessToken, err := s.validAccessToken(ctx, userID, ProviderGmail)
	if err != nil {
		return "", err
	}
	var emails []gmailSvc.EmailSummary
	if query != "" {
		emails, err = s.gmailSvc.SearchEmails(ctx, accessToken, query, n)
	} else {
		emails, err = s.gmailSvc.ListRecent(ctx, accessToken, n)
	}
	if err != nil {
		return s.handleTokenError(ctx, err, userID, ProviderGmail)
	}
	if len(emails) == 0 {
		return "No emails found.", nil
	}
	var sb strings.Builder
	for i, e := range emails {
		read := "unread"
		if e.IsRead {
			read = "read"
		}
		fmt.Fprintf(&sb, "%d. From: %s | Subject: %s | %s | %s\n   Preview: %s\n",
			i+1, e.From, e.Subject, e.Date, read, e.Snippet)
	}
	return sb.String(), nil
}

func (s *Service) readEmail(ctx context.Context, userID, messageID string) (string, error) {
	if messageID == "" {
		return "", fmt.Errorf("message_id required to read an email")
	}
	accessToken, err := s.validAccessToken(ctx, userID, ProviderGmail)
	if err != nil {
		return "", err
	}
	email, err := s.gmailSvc.ReadEmail(ctx, accessToken, messageID)
	if err != nil {
		return s.handleTokenError(ctx, err, userID, ProviderGmail)
	}
	return fmt.Sprintf("From: %s\nSubject: %s\nDate: %s\n\n%s",
		email.From, email.Subject, email.Date, email.Body), nil
}

func (s *Service) getCalendarEvents(ctx context.Context, userID string, data map[string]any) (string, error) {
	accessToken, err := s.validAccessToken(ctx, userID, ProviderCalendar)
	if err != nil {
		return "", err
	}
	period, _ := data["period"].(string)
	loc := time.UTC
	if tz, _ := data["timezone"].(string); tz != "" {
		if l, loadErr := time.LoadLocation(tz); loadErr == nil {
			loc = l
		}
	}
	var events []calendarSvc.CalendarEvent
	switch period {
	case "tomorrow":
		events, err = s.calendarSvc.GetTomorrow(ctx, accessToken, loc)
	default:
		events, err = s.calendarSvc.GetToday(ctx, accessToken, loc)
	}
	if err != nil {
		return s.handleTokenError(ctx, err, userID, ProviderCalendar)
	}
	return formatEvents(events, period), nil
}

func (s *Service) getNextMeeting(ctx context.Context, userID string) (string, error) {
	accessToken, err := s.validAccessToken(ctx, userID, ProviderCalendar)
	if err != nil {
		return "", err
	}
	event, err := s.calendarSvc.GetNextMeeting(ctx, accessToken)
	if err != nil {
		return s.handleTokenError(ctx, err, userID, ProviderCalendar)
	}
	if event == nil {
		return "You have no upcoming events.", nil
	}
	return fmt.Sprintf("Next meeting: %s starting at %s.", event.Title, event.Start), nil
}

// ── token lifecycle helpers ───────────────────────────────────────────────────

func (s *Service) validAccessToken(ctx context.Context, userID, provider string) (string, error) {
	ig, err := s.repo.GetByUserAndProvider(ctx, userID, provider)
	if err != nil || ig.Status != StatusConnected {
		return "", fmt.Errorf("%s is not connected — connect it from the Integrations screen", provider)
	}
	if ig.AccessTokenEnc == nil {
		return "", fmt.Errorf("%s token missing — please reconnect", provider)
	}
	accessToken, err := Decrypt(s.encKey, *ig.AccessTokenEnc)
	if err != nil {
		return "", fmt.Errorf("decrypt access token: %w", err)
	}
	if ig.ExpiresAt != nil && time.Until(*ig.ExpiresAt) < 5*time.Minute {
		return s.refreshToken(ctx, ig, accessToken)
	}
	return accessToken, nil
}

func (s *Service) refreshToken(ctx context.Context, ig *Integration, fallback string) (string, error) {
	if ig.RefreshTokenEnc == nil {
		return fallback, nil
	}

	// Serialise refresh calls for this user+provider to prevent token corruption
	// when multiple requests arrive at the same time.
	muKey := ig.UserID + "|" + ig.Provider
	mu, _ := s.refreshMu.LoadOrStore(muKey, &sync.Mutex{})
	mu.(*sync.Mutex).Lock()
	defer mu.(*sync.Mutex).Unlock()

	// Re-read the row after acquiring the lock — another goroutine may have
	// already refreshed it while we were waiting.
	fresh, err := s.repo.GetByUserAndProvider(ctx, ig.UserID, ig.Provider)
	if err == nil && fresh.ExpiresAt != nil && time.Until(*fresh.ExpiresAt) >= 5*time.Minute &&
		fresh.AccessTokenEnc != nil {
		if tok, decErr := Decrypt(s.encKey, *fresh.AccessTokenEnc); decErr == nil {
			return tok, nil
		}
	}

	refreshToken, err := Decrypt(s.encKey, *ig.RefreshTokenEnc)
	if err != nil {
		return fallback, nil
	}
	result, err := s.google.RefreshAccessToken(ctx, refreshToken)
	if err != nil {
		log.Printf("token refresh failed for provider=%s: %v", ig.Provider, err)
		return fallback, nil
	}
	accessEnc, err := Encrypt(s.encKey, result.AccessToken)
	if err != nil {
		return fallback, nil
	}
	exp := result.ExpiresAt
	_ = s.repo.UpdateTokens(ctx, ig.UserID, ig.Provider, &accessEnc, nil, &exp)
	return result.AccessToken, nil
}

func (s *Service) handleTokenError(ctx context.Context, err error, userID, provider string) (string, error) {
	if strings.Contains(err.Error(), "token_expired") {
		s.repo.SetError(ctx, userID, provider, "token expired — please reconnect")
		return "", fmt.Errorf("%s session expired — please reconnect from the Integrations screen", provider)
	}
	return "", err
}

// ── utilities ─────────────────────────────────────────────────────────────────

func formatEvents(events []calendarSvc.CalendarEvent, period string) string {
	label := "Today"
	if period == "tomorrow" {
		label = "Tomorrow"
	}
	if len(events) == 0 {
		return fmt.Sprintf("%s you have no events.", label)
	}
	var sb strings.Builder
	fmt.Fprintf(&sb, "%s you have %d event(s):\n", label, len(events))
	for i, e := range events {
		if e.IsAllDay {
			fmt.Fprintf(&sb, "%d. %s (all day)\n", i+1, e.Title)
		} else {
			fmt.Fprintf(&sb, "%d. %s — %s to %s\n", i+1, e.Title, e.Start, e.End)
		}
		if e.Location != "" {
			fmt.Fprintf(&sb, "   Location: %s\n", e.Location)
		}
	}
	return sb.String()
}

func sanitizeConfig(cfg map[string]any) map[string]any {
	out := make(map[string]any, len(cfg))
	for k, v := range cfg {
		if k == "pkce_verifier" {
			continue
		}
		out[k] = v
	}
	if len(out) == 0 {
		return nil
	}
	return out
}

func intOrDefault(data map[string]any, key string, def int) int {
	if v, ok := data[key]; ok {
		switch n := v.(type) {
		case float64:
			return int(n)
		case int:
			return n
		}
	}
	return def
}

// IsIntegrationAction returns true if the action type belongs to integrations.
func IsIntegrationAction(actionType string) bool {
	switch actionType {
	case "GET_WEATHER", "GET_UNREAD_EMAILS", "LIST_RECENT_EMAILS",
		"SEARCH_EMAILS", "READ_EMAIL", "SUMMARIZE_EMAIL",
		"GET_CALENDAR_EVENTS", "GET_NEXT_MEETING":
		return true
	}
	return false
}
