package service

import (
	"context"
	"fmt"

	"github.com/ahmad/jarvis/backend/internal/model"
	"github.com/ahmad/jarvis/backend/internal/repository"
)

type ConversationService struct {
	repo *repository.ConversationRepository
}

func NewConversationService(repo *repository.ConversationRepository) *ConversationService {
	return &ConversationService{repo: repo}
}

func (s *ConversationService) ListConversations(ctx context.Context, userID string) ([]model.Conversation, error) {
	if userID == "" {
		return nil, fmt.Errorf("user_id is required")
	}
	return s.repo.ListByUserID(ctx, userID)
}

func (s *ConversationService) CreateConversation(ctx context.Context, userID, title string) (*model.Conversation, error) {
	if userID == "" {
		return nil, fmt.Errorf("user_id is required")
	}
	return s.repo.Create(ctx, userID, title)
}

func (s *ConversationService) GetMessages(ctx context.Context, conversationID string) ([]model.Message, error) {
	if _, err := s.repo.GetByID(ctx, conversationID); err != nil {
		return nil, fmt.Errorf("conversation not found")
	}
	return s.repo.ListMessages(ctx, conversationID)
}

func (s *ConversationService) AddMessage(ctx context.Context, conversationID, role, content string) (*model.Message, error) {
	if _, err := s.repo.GetByID(ctx, conversationID); err != nil {
		return nil, fmt.Errorf("conversation not found")
	}
	return s.repo.AddMessage(ctx, conversationID, role, content)
}

// VerifyOwnership confirms that conversationID belongs to userID.
// Returns an error if not found or ownership mismatch.
func (s *ConversationService) VerifyOwnership(ctx context.Context, conversationID, userID string) error {
	conv, err := s.repo.GetByID(ctx, conversationID)
	if err != nil {
		return fmt.Errorf("conversation not found")
	}
	if conv.UserID != userID {
		return fmt.Errorf("conversation not found")
	}
	return nil
}
