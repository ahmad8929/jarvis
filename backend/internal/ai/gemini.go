package ai

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"time"
)

const geminiBaseURL = "https://generativelanguage.googleapis.com/v1beta/models"

// HistoryMessage is a single turn in conversation history sent to Gemini.
type HistoryMessage struct {
	Role    string // "user" or "model"
	Content string
}

// Client wraps the Gemini REST API.
type Client struct {
	apiKey     string
	model      string
	httpClient *http.Client
}

// NewClient creates a Gemini client. Returns an error if apiKey is empty.
func NewClient(apiKey, model string, timeout time.Duration) (*Client, error) {
	if apiKey == "" {
		return nil, fmt.Errorf("GEMINI_API_KEY is not set")
	}
	if model == "" {
		model = "gemini-2.0-flash-lite"
	}
	return &Client{
		apiKey: apiKey,
		model:  model,
		httpClient: &http.Client{
			Timeout: timeout,
		},
	}, nil
}

// --- REST request/response structures ---

type part struct {
	Text string `json:"text"`
}

type content struct {
	Role  string `json:"role"`
	Parts []part `json:"parts"`
}

type systemInstruction struct {
	Parts []part `json:"parts"`
}

type generateRequest struct {
	SystemInstruction *systemInstruction `json:"system_instruction,omitempty"`
	Contents          []content          `json:"contents"`
}

type candidate struct {
	Content content `json:"content"`
}

type generateResponse struct {
	Candidates []candidate `json:"candidates"`
	Error      *apiError   `json:"error,omitempty"`
}

type apiError struct {
	Code    int    `json:"code"`
	Message string `json:"message"`
	Status  string `json:"status"`
}

// Chat sends conversation history plus the new user message to Gemini and
// returns the assistant's reply text.
func (c *Client) Chat(ctx context.Context, history []HistoryMessage, userMessage string) (string, error) {
	return c.ChatWithContext(ctx, history, userMessage, "")
}

// ChatWithContext is like Chat but prepends a memory context block to the system
// instruction when memoryContext is non-empty. The memory context is treated as
// background knowledge, not as new instructions.
func (c *Client) ChatWithContext(ctx context.Context, history []HistoryMessage, userMessage, memoryContext string) (string, error) {
	contents := make([]content, 0, len(history)+1)

	for _, h := range history {
		role := h.Role
		if role == "assistant" {
			role = "model"
		}
		contents = append(contents, content{
			Role:  role,
			Parts: []part{{Text: h.Content}},
		})
	}
	contents = append(contents, content{
		Role:  "user",
		Parts: []part{{Text: userMessage}},
	})

	sysText := SystemInstruction
	if memoryContext != "" {
		sysText = SystemInstruction + "\n\n" + memoryContext
	}

	reqBody := generateRequest{
		SystemInstruction: &systemInstruction{
			Parts: []part{{Text: sysText}},
		},
		Contents: contents,
	}

	return c.callGenerateContent(ctx, reqBody)
}

// callGenerateContent is the shared REST call used by both Chat and ExtractMemories.
func (c *Client) callGenerateContent(ctx context.Context, reqBody generateRequest) (string, error) {
	bodyBytes, err := json.Marshal(reqBody)
	if err != nil {
		return "", fmt.Errorf("marshal request: %w", err)
	}

	url := fmt.Sprintf("%s/%s:generateContent?key=%s", geminiBaseURL, c.model, c.apiKey)

	httpReq, err := http.NewRequestWithContext(ctx, http.MethodPost, url, bytes.NewReader(bodyBytes))
	if err != nil {
		return "", fmt.Errorf("build request: %w", err)
	}
	httpReq.Header.Set("Content-Type", "application/json")

	resp, err := c.httpClient.Do(httpReq)
	if err != nil {
		if ctx.Err() == context.DeadlineExceeded {
			return "", fmt.Errorf("gemini request timed out")
		}
		return "", fmt.Errorf("gemini request failed: %w", err)
	}
	defer resp.Body.Close()

	respBytes, err := io.ReadAll(io.LimitReader(resp.Body, 1<<20)) // cap at 1 MB
	if err != nil {
		return "", fmt.Errorf("read response: %w", err)
	}

	var geminiResp generateResponse
	if err := json.Unmarshal(respBytes, &geminiResp); err != nil {
		return "", fmt.Errorf("parse response: %w", err)
	}

	if geminiResp.Error != nil {
		e := geminiResp.Error
		switch e.Code {
		case 429:
			return "", fmt.Errorf("gemini rate limit exceeded — try again later")
		case 400:
			return "", fmt.Errorf("gemini rejected the request: %s", e.Message)
		case 403:
			return "", fmt.Errorf("gemini API key is invalid or lacks permission")
		default:
			return "", fmt.Errorf("gemini error %d: %s", e.Code, e.Message)
		}
	}

	if resp.StatusCode != http.StatusOK {
		return "", fmt.Errorf("gemini returned HTTP %d", resp.StatusCode)
	}

	if len(geminiResp.Candidates) == 0 || len(geminiResp.Candidates[0].Content.Parts) == 0 {
		return "", fmt.Errorf("gemini returned an empty response")
	}

	return geminiResp.Candidates[0].Content.Parts[0].Text, nil
}
