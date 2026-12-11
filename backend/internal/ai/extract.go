package ai

import (
	"context"
	"encoding/json"
	"fmt"
	"strings"
)

// MemoryCandidate is a single extracted memory returned by Gemini.
type MemoryCandidate struct {
	Category   string   `json:"category"`
	Key        string   `json:"key"`
	Value      string   `json:"value"`
	Source     string   `json:"source"`
	Confidence float64  `json:"confidence"`
}

const extractionPrompt = `You are a memory extraction assistant. Analyze the following conversation exchange and identify facts about the USER that are worth remembering long-term.

User message: %q
Assistant message: %q

Extract ONLY facts that meet ALL of these criteria:
1. Explicitly stated or strongly implied by the user (not by the assistant)
2. Useful to remember in future conversations
3. Stable over time (not temporary or one-off statements)
4. NOT sensitive (no passwords, API keys, tokens, financial data, medical details, or personal credentials)
5. NOT about the AI or how it works

Category must be one of: profile, preference, routine, project, instruction, other
Source must be "explicit" (user clearly stated it) or "inferred" (reasonably implied)
Confidence must be a float between 0.0 and 1.0

Return ONLY a JSON array. If no memories should be saved, return: []

Example valid response:
[{"category":"profile","key":"user_name","value":"Ahmad","source":"explicit","confidence":0.98}]

Return ONLY the JSON array with no other text, markdown, or explanation.`

// ExtractMemories asks Gemini to identify long-term facts from a single exchange.
// It returns an empty slice (not an error) if Gemini finds nothing worth saving.
// A parse error is returned only if the response is structurally invalid.
func (c *Client) ExtractMemories(ctx context.Context, userMessage, assistantMessage string) ([]MemoryCandidate, error) {
	prompt := fmt.Sprintf(extractionPrompt, userMessage, assistantMessage)

	// Use a minimal system instruction for extraction — we want structured JSON, not conversation.
	reqBody := generateRequest{
		Contents: []content{
			{Role: "user", Parts: []part{{Text: prompt}}},
		},
	}

	reply, err := c.callGenerateContent(ctx, reqBody)
	if err != nil {
		return nil, fmt.Errorf("extraction call: %w", err)
	}

	// Strip markdown code fences if Gemini wraps the JSON in ```json ... ```
	reply = strings.TrimSpace(reply)
	reply = strings.TrimPrefix(reply, "```json")
	reply = strings.TrimPrefix(reply, "```")
	reply = strings.TrimSuffix(reply, "```")
	reply = strings.TrimSpace(reply)

	var candidates []MemoryCandidate
	if err := json.Unmarshal([]byte(reply), &candidates); err != nil {
		// Not a fatal error — just means we got an unexpected response format.
		return nil, fmt.Errorf("parse extraction response: %w (raw: %.200s)", err, reply)
	}

	return validateCandidates(candidates), nil
}

// validateCandidates filters out any candidate that fails basic sanity checks.
func validateCandidates(raw []MemoryCandidate) []MemoryCandidate {
	validCategories := map[string]bool{
		"profile": true, "preference": true, "routine": true,
		"project": true, "instruction": true, "other": true,
	}
	validSources := map[string]bool{"explicit": true, "inferred": true}

	var out []MemoryCandidate
	for _, c := range raw {
		c.Key = strings.TrimSpace(c.Key)
		c.Value = strings.TrimSpace(c.Value)

		if !validCategories[c.Category] { continue }
		if !validSources[c.Source]      { continue }
		if c.Key == ""   || len(c.Key) > 128  { continue }
		if c.Value == "" || len(c.Value) > 1024 { continue }
		if c.Confidence < 0.0 || c.Confidence > 1.0 { c.Confidence = 0.5 }

		// Skip obvious low-confidence noise
		if c.Confidence < 0.4 { continue }

		out = append(out, c)
	}
	return out
}
