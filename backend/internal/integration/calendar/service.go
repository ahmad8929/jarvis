// Package calendar provides read-only access to Google Calendar API.
package calendar

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"time"
)

const baseURL = "https://www.googleapis.com/calendar/v3/calendars/primary/events"

// CalendarEvent is one event from Google Calendar.
type CalendarEvent struct {
	ID          string
	Title       string
	Start       string
	End         string
	Location    string
	Description string
	IsAllDay    bool
}

// Service wraps read-only Calendar operations.
type Service struct {
	httpClient *http.Client
}

func NewService() *Service {
	return &Service{httpClient: &http.Client{Timeout: 15 * time.Second}}
}

// GetEvents returns events between timeMin and timeMax (up to 20).
func (s *Service) GetEvents(ctx context.Context, accessToken string, timeMin, timeMax time.Time) ([]CalendarEvent, error) {
	url := fmt.Sprintf(
		"%s?timeMin=%s&timeMax=%s&orderBy=startTime&singleEvents=true&maxResults=20&fields=items(id,summary,start,end,location,description)",
		baseURL,
		timeMin.UTC().Format(time.RFC3339),
		timeMax.UTC().Format(time.RFC3339),
	)
	return s.fetchEvents(ctx, accessToken, url)
}

// GetToday returns all events for the current calendar day.
func (s *Service) GetToday(ctx context.Context, accessToken string, loc *time.Location) ([]CalendarEvent, error) {
	now := time.Now().In(loc)
	start := time.Date(now.Year(), now.Month(), now.Day(), 0, 0, 0, 0, loc)
	return s.GetEvents(ctx, accessToken, start, start.Add(24*time.Hour))
}

// GetTomorrow returns all events for the next calendar day.
func (s *Service) GetTomorrow(ctx context.Context, accessToken string, loc *time.Location) ([]CalendarEvent, error) {
	now := time.Now().In(loc)
	start := time.Date(now.Year(), now.Month(), now.Day()+1, 0, 0, 0, 0, loc)
	return s.GetEvents(ctx, accessToken, start, start.Add(24*time.Hour))
}

// GetNextMeeting returns the single next upcoming event.
func (s *Service) GetNextMeeting(ctx context.Context, accessToken string) (*CalendarEvent, error) {
	url := fmt.Sprintf(
		"%s?timeMin=%s&orderBy=startTime&singleEvents=true&maxResults=1&fields=items(id,summary,start,end,location,description)",
		baseURL, time.Now().UTC().Format(time.RFC3339))
	events, err := s.fetchEvents(ctx, accessToken, url)
	if err != nil {
		return nil, err
	}
	if len(events) == 0 {
		return nil, nil
	}
	return &events[0], nil
}

// ── private helpers ───────────────────────────────────────────────────────────

type calendarResponse struct {
	Items []calendarItem `json:"items"`
}

type calendarItem struct {
	ID          string       `json:"id"`
	Summary     string       `json:"summary"`
	Start       calendarTime `json:"start"`
	End         calendarTime `json:"end"`
	Location    string       `json:"location"`
	Description string       `json:"description"`
}

type calendarTime struct {
	DateTime string `json:"dateTime"`
	Date     string `json:"date"`
}

func (s *Service) fetchEvents(ctx context.Context, accessToken, url string) ([]CalendarEvent, error) {
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("Authorization", "Bearer "+accessToken)

	resp, err := s.httpClient.Do(req)
	if err != nil {
		return nil, fmt.Errorf("calendar http: %w", err)
	}
	defer resp.Body.Close()

	body, _ := io.ReadAll(io.LimitReader(resp.Body, 256*1024))
	if resp.StatusCode == http.StatusUnauthorized {
		return nil, fmt.Errorf("calendar_token_expired")
	}
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("calendar api %d", resp.StatusCode)
	}

	var cal calendarResponse
	if err := json.Unmarshal(body, &cal); err != nil {
		return nil, fmt.Errorf("parse calendar response: %w", err)
	}

	events := make([]CalendarEvent, 0, len(cal.Items))
	for _, item := range cal.Items {
		start, end, isAllDay := item.Start.DateTime, item.End.DateTime, false
		if start == "" {
			start, end, isAllDay = item.Start.Date, item.End.Date, true
		}
		events = append(events, CalendarEvent{
			ID:          item.ID,
			Title:       item.Summary,
			Start:       start,
			End:         end,
			Location:    item.Location,
			Description: item.Description,
			IsAllDay:    isAllDay,
		})
	}
	return events, nil
}
