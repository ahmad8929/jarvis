// Package gmail provides read-only access to the Gmail API.
// Tokens are passed in by the caller — this package never stores credentials.
package gmail

import (
	"context"
	"encoding/base64"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"strings"
	"time"
)

const baseURL = "https://gmail.googleapis.com/gmail/v1/users/me"

// EmailSummary is stripped metadata for one Gmail message (no body).
type EmailSummary struct {
	ID      string
	From    string
	Subject string
	Snippet string
	Date    string
	IsRead  bool
}

// EmailBody includes the full plain-text body.
type EmailBody struct {
	EmailSummary
	Body string
}

// Service wraps read-only Gmail operations.
type Service struct {
	httpClient *http.Client
}

func NewService() *Service {
	return &Service{httpClient: &http.Client{Timeout: 15 * time.Second}}
}

// GetUnreadCount returns the number of unread messages in the inbox.
func (s *Service) GetUnreadCount(ctx context.Context, accessToken string) (int, error) {
	var resp struct {
		ResultSizeEstimate int `json:"resultSizeEstimate"`
	}
	if err := s.get(ctx, accessToken,
		baseURL+"/messages?q=is:unread&maxResults=1&fields=resultSizeEstimate", &resp); err != nil {
		return 0, err
	}
	return resp.ResultSizeEstimate, nil
}

// ListRecent returns up to maxResults email summaries.
func (s *Service) ListRecent(ctx context.Context, accessToken string, maxResults int) ([]EmailSummary, error) {
	var listResp struct {
		Messages []struct {
			ID string `json:"id"`
		} `json:"messages"`
	}
	url := fmt.Sprintf("%s/messages?maxResults=%d&fields=messages/id", baseURL, maxResults)
	if err := s.get(ctx, accessToken, url, &listResp); err != nil {
		return nil, err
	}
	var results []EmailSummary
	for _, m := range listResp.Messages {
		summary, err := s.getMetadata(ctx, accessToken, m.ID)
		if err != nil {
			continue
		}
		results = append(results, *summary)
	}
	return results, nil
}

// SearchEmails runs a Gmail query and returns up to maxResults summaries.
func (s *Service) SearchEmails(ctx context.Context, accessToken, query string, maxResults int) ([]EmailSummary, error) {
	var listResp struct {
		Messages []struct {
			ID string `json:"id"`
		} `json:"messages"`
	}
	escaped := strings.ReplaceAll(query, " ", "+")
	url := fmt.Sprintf("%s/messages?q=%s&maxResults=%d&fields=messages/id", baseURL, escaped, maxResults)
	if err := s.get(ctx, accessToken, url, &listResp); err != nil {
		return nil, err
	}
	var results []EmailSummary
	for _, m := range listResp.Messages {
		summary, err := s.getMetadata(ctx, accessToken, m.ID)
		if err != nil {
			continue
		}
		results = append(results, *summary)
	}
	return results, nil
}

// ReadEmail returns the full plain-text body of a single message.
func (s *Service) ReadEmail(ctx context.Context, accessToken, messageID string) (*EmailBody, error) {
	var msg gmailMessage
	url := fmt.Sprintf("%s/messages/%s?format=full", baseURL, messageID)
	if err := s.get(ctx, accessToken, url, &msg); err != nil {
		return nil, err
	}
	summary := EmailSummary{
		ID:      msg.ID,
		Snippet: msg.Snippet,
		IsRead:  !containsLabel(msg.LabelIDs, "UNREAD"),
	}
	for _, h := range msg.Payload.Headers {
		switch h.Name {
		case "From":
			summary.From = h.Value
		case "Subject":
			summary.Subject = h.Value
		case "Date":
			summary.Date = h.Value
		}
	}
	body := extractBodyFromMessage(msg)
	return &EmailBody{EmailSummary: summary, Body: body}, nil
}

// ── private helpers ───────────────────────────────────────────────────────────

type gmailMessage struct {
	ID       string   `json:"id"`
	Snippet  string   `json:"snippet"`
	LabelIDs []string `json:"labelIds"`
	Payload  struct {
		Headers []struct {
			Name  string `json:"name"`
			Value string `json:"value"`
		} `json:"headers"`
		MimeType string `json:"mimeType"`
		Body     struct {
			Data string `json:"data"`
		} `json:"body"`
		Parts []gmailPart `json:"parts"`
	} `json:"payload"`
}

type gmailPart struct {
	MimeType string `json:"mimeType"`
	Body     struct {
		Data string `json:"data"`
	} `json:"body"`
	Parts []gmailPart `json:"parts"`
}

func (s *Service) getMetadata(ctx context.Context, accessToken, id string) (*EmailSummary, error) {
	var msg struct {
		ID       string   `json:"id"`
		Snippet  string   `json:"snippet"`
		LabelIDs []string `json:"labelIds"`
		Payload  struct {
			Headers []struct {
				Name  string `json:"name"`
				Value string `json:"value"`
			} `json:"headers"`
		} `json:"payload"`
	}
	url := fmt.Sprintf(
		"%s/messages/%s?format=metadata&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date&fields=id,snippet,labelIds,payload/headers",
		baseURL, id)
	if err := s.get(ctx, accessToken, url, &msg); err != nil {
		return nil, err
	}
	sum := &EmailSummary{
		ID:      msg.ID,
		Snippet: msg.Snippet,
		IsRead:  !containsLabel(msg.LabelIDs, "UNREAD"),
	}
	for _, h := range msg.Payload.Headers {
		switch h.Name {
		case "From":
			sum.From = h.Value
		case "Subject":
			sum.Subject = h.Value
		case "Date":
			sum.Date = h.Value
		}
	}
	return sum, nil
}

func (s *Service) get(ctx context.Context, accessToken, url string, out any) error {
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		return err
	}
	req.Header.Set("Authorization", "Bearer "+accessToken)
	resp, err := s.httpClient.Do(req)
	if err != nil {
		return fmt.Errorf("gmail http: %w", err)
	}
	defer resp.Body.Close()
	body, _ := io.ReadAll(io.LimitReader(resp.Body, 512*1024))
	if resp.StatusCode == http.StatusUnauthorized {
		return fmt.Errorf("gmail_token_expired")
	}
	if resp.StatusCode != http.StatusOK {
		return fmt.Errorf("gmail api %d", resp.StatusCode)
	}
	return json.Unmarshal(body, out)
}

func containsLabel(labels []string, label string) bool {
	for _, l := range labels {
		if l == label {
			return true
		}
	}
	return false
}

func extractBodyFromMessage(msg gmailMessage) string {
	text := decodeBase64(msg.Payload.Body.Data)
	if text != "" {
		return text
	}
	return findPlainText(msg.Payload.Parts)
}

func findPlainText(parts []gmailPart) string {
	for _, p := range parts {
		if p.MimeType == "text/plain" {
			if t := decodeBase64(p.Body.Data); t != "" {
				return t
			}
		}
		if sub := findPlainText(p.Parts); sub != "" {
			return sub
		}
	}
	return ""
}

func decodeBase64(s string) string {
	if s == "" {
		return ""
	}
	b, err := base64.URLEncoding.DecodeString(s)
	if err != nil {
		b, err = base64.StdEncoding.DecodeString(s)
		if err != nil {
			return ""
		}
	}
	return string(b)
}
