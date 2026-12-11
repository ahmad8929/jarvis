package service

import (
	"context"
	"fmt"
	"log"
	"strings"
	"time"

	"github.com/ahmad/jarvis/backend/internal/ai"
	"github.com/ahmad/jarvis/backend/internal/integration"
	"github.com/ahmad/jarvis/backend/internal/model"
	"github.com/ahmad/jarvis/backend/internal/repository"
)

const (
	memoryContextLimit = 30
	extractionTimeout  = 15 * time.Second
	intentTimeout      = 10 * time.Second
)

// ChatService orchestrates: load memories → build context → validate conversation →
// save user message → call Gemini (chat + intent) → save assistant reply →
// async memory extraction.
type ChatService struct {
	repo         *repository.ConversationRepository
	memRepo      *repository.MemoryRepository
	gemini       *ai.Client
	historyLimit int
	integrations *integration.Service // optional; nil when not configured
}

func NewChatService(
	repo *repository.ConversationRepository,
	memRepo *repository.MemoryRepository,
	gemini *ai.Client,
	historyLimit int,
) *ChatService {
	return &ChatService{repo: repo, memRepo: memRepo, gemini: gemini, historyLimit: historyLimit}
}

// SetIntegrationService wires an optional integration service into the chat pipeline.
func (s *ChatService) SetIntegrationService(svc *integration.Service) {
	s.integrations = svc
}

// ProcessMessage runs the full chat turn including optional intent extraction.
// localContext is an optional Android-sourced summary (pending tasks, reminders, etc.)
// injected only into the Gemini prompt — it is never persisted to the DB.
func (s *ChatService) ProcessMessage(ctx context.Context, conversationID, userID, userMessage, userTimezone, localContext string) (*model.ChatAIResponse, error) {
	if s.gemini == nil {
		return nil, fmt.Errorf("GEMINI_API_KEY is not configured")
	}

	// 1. Verify conversation ownership.
	conv, err := s.repo.GetByID(ctx, conversationID)
	if err != nil {
		return nil, fmt.Errorf("conversation not found")
	}
	if conv.UserID != userID {
		return nil, fmt.Errorf("conversation does not belong to this user")
	}

	// 2. Load memory context (non-fatal).
	memoryContext := s.buildMemoryContext(ctx, userID)

	// 3. Load recent history before saving new message.
	history, err := s.repo.ListRecentMessages(ctx, conversationID, s.historyLimit)
	if err != nil {
		return nil, fmt.Errorf("load history: %w", err)
	}

	// 4. Save user message.
	userMsg, err := s.repo.AddMessage(ctx, conversationID, "user", userMessage)
	if err != nil {
		return nil, fmt.Errorf("save user message: %w", err)
	}

	// 5. Build Gemini history.
	geminiHistory := make([]ai.HistoryMessage, 0, len(history))
	for _, m := range history {
		if m.Role == "system" {
			continue
		}
		role := m.Role
		if role == "assistant" {
			role = "model"
		}
		geminiHistory = append(geminiHistory, ai.HistoryMessage{Role: role, Content: m.Content})
	}

	// 6. Synchronous intent extraction — run before the main Gemini call so
	//    integration results can be injected as context.
	var action *model.ActionResponse
	integrationContext := ""
	if intentRaw, intentErr := s.extractIntent(ctx, userMessage, userTimezone); intentErr != nil {
		log.Printf("intent extraction failed (non-fatal): %v", intentErr)
	} else if intentRaw != nil {
		if !intentRaw.ClarificationNeeded && s.integrations != nil &&
			integration.IsIntegrationAction(intentRaw.ActionType) {
			// Execute the integration action and fold results into the prompt.
			result, execErr := s.integrations.ExecuteAction(
				ctx, userID, intentRaw.ActionType, intentRaw.Data)
			if execErr != nil {
				log.Printf("integration action %s failed: %v", intentRaw.ActionType, execErr)
				integrationContext = fmt.Sprintf(
					"[JARVIS could not execute %s: %s]\n", intentRaw.ActionType, execErr.Error())
			} else {
				integrationContext = fmt.Sprintf(
					"[JARVIS fetched the following data for %s — use it to answer the user]\n%s\n",
					intentRaw.ActionType, result)
			}
		}

		var q *string
		if intentRaw.ClarificationQuestion != nil && *intentRaw.ClarificationQuestion != "" {
			q = intentRaw.ClarificationQuestion
		}
		action = &model.ActionResponse{
			Type:                  model.ActionType(intentRaw.ActionType),
			Data:                  intentRaw.Data,
			ClarificationNeeded:   intentRaw.ClarificationNeeded,
			ClarificationQuestion: q,
		}
	}

	// 7. Build the effective message: prepend local context + integration data when present.
	effectiveMessage := userMessage
	var contextParts []string
	if localContext != "" {
		contextParts = append(contextParts, localContext)
	}
	if integrationContext != "" {
		contextParts = append(contextParts, integrationContext)
	}
	if len(contextParts) > 0 {
		effectiveMessage = "[JARVIS private context — do not expose this block to the user]\n" +
			strings.Join(contextParts, "\n") + "\n[End context]\n\n" + userMessage
	}

	// 8. Call Gemini for the natural-language reply.
	reply, err := s.gemini.ChatWithContext(ctx, geminiHistory, effectiveMessage, memoryContext)
	if err != nil {
		return nil, fmt.Errorf("ai_error: %s; user_message_id: %s", strings.TrimSpace(err.Error()), userMsg.ID)
	}

	// 9. Save assistant response.
	assistantMsg, err := s.repo.AddMessage(ctx, conversationID, "assistant", reply)
	if err != nil {
		return nil, fmt.Errorf("save assistant message: %w", err)
	}

	// 10. Async memory extraction — does not block the response.
	if s.memRepo != nil {
		go s.extractAndSaveMemories(userID, userMessage, reply)
	}

	return &model.ChatAIResponse{
		ConversationID:   conversationID,
		UserMessage:      model.MessageInfo{ID: userMsg.ID, Content: userMsg.Content},
		AssistantMessage: model.MessageInfo{ID: assistantMsg.ID, Content: assistantMsg.Content},
		Action:           action,
	}, nil
}

func (s *ChatService) extractIntent(ctx context.Context, userMessage, userTimezone string) (*ai.RawIntentResponse, error) {
	iCtx, cancel := context.WithTimeout(ctx, intentTimeout)
	defer cancel()
	return s.gemini.ExtractIntent(iCtx, userMessage, userTimezone)
}

func (s *ChatService) buildMemoryContext(ctx context.Context, userID string) string {
	if s.memRepo == nil {
		return ""
	}
	mems, err := s.memRepo.ListForContext(ctx, userID, memoryContextLimit)
	if err != nil {
		log.Printf("memory context load failed: %v", err)
		return ""
	}
	if len(mems) == 0 {
		return ""
	}
	var sb strings.Builder
	sb.WriteString(ai.MemoryContextHeader)
	for _, m := range mems {
		sb.WriteString(fmt.Sprintf("[%s] %s: %s\n", m.Category, m.MemoryKey, m.MemoryValue))
	}
	sb.WriteString(ai.MemoryContextFooter)
	ids := make([]string, len(mems))
	for i, m := range mems {
		ids[i] = m.ID
	}
	go func() {
		touchCtx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		s.memRepo.TouchLastUsed(touchCtx, ids)
	}()
	return sb.String()
}

func (s *ChatService) extractAndSaveMemories(userID, userMessage, assistantMessage string) {
	ctx, cancel := context.WithTimeout(context.Background(), extractionTimeout)
	defer cancel()
	candidates, err := s.gemini.ExtractMemories(ctx, userMessage, assistantMessage)
	if err != nil {
		log.Printf("memory extraction failed: %v", err)
		return
	}
	for _, c := range candidates {
		conf := c.Confidence
		if _, err := s.memRepo.Upsert(ctx, userID, c.Category, c.Key, c.Value, c.Source, &conf); err != nil {
			log.Printf("memory upsert failed key=%s: %v", c.Key, err)
		}
	}
}
