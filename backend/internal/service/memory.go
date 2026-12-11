package service

import (
	"context"
	"fmt"
	"strings"

	"github.com/ahmad/jarvis/backend/internal/model"
	"github.com/ahmad/jarvis/backend/internal/repository"
)

// MemoryService enforces ownership rules and input validation.
//
// NOTE: user_id is a development placeholder with no authentication.
// In production every write must be authenticated.
type MemoryService struct {
	repo *repository.MemoryRepository
}

func NewMemoryService(repo *repository.MemoryRepository) *MemoryService {
	return &MemoryService{repo: repo}
}

func (s *MemoryService) List(ctx context.Context, userID string) ([]model.Memory, error) {
	if userID == "" {
		return nil, fmt.Errorf("user_id is required")
	}
	return s.repo.ListByUser(ctx, userID)
}

func (s *MemoryService) Search(ctx context.Context, userID, query string) ([]model.Memory, error) {
	if userID == "" {
		return nil, fmt.Errorf("user_id is required")
	}
	query = strings.TrimSpace(query)
	if query == "" {
		return nil, fmt.Errorf("search query is required")
	}
	return s.repo.Search(ctx, userID, query)
}

func (s *MemoryService) Create(ctx context.Context, req *model.CreateMemoryRequest) (*model.Memory, error) {
	if err := validateMemoryInput(req.Category, req.MemoryKey, req.MemoryValue); err != nil {
		return nil, err
	}
	source := req.Source
	if source == "" {
		source = "explicit"
	}
	if !model.ValidMemorySources[source] {
		return nil, fmt.Errorf("source must be 'explicit' or 'inferred'")
	}
	return s.repo.Upsert(ctx, req.UserID, req.Category, req.MemoryKey, req.MemoryValue, source, req.Confidence)
}

func (s *MemoryService) Update(ctx context.Context, id, userID string, req *model.UpdateMemoryRequest) (*model.Memory, error) {
	existing, err := s.repo.GetByID(ctx, id)
	if err != nil {
		return nil, fmt.Errorf("memory not found")
	}
	if existing.UserID != userID {
		return nil, fmt.Errorf("memory not found") // hide existence from other users
	}
	if req.Category != nil && !model.ValidMemoryCategories[*req.Category] {
		return nil, fmt.Errorf("invalid category")
	}
	if req.MemoryValue != nil && strings.TrimSpace(*req.MemoryValue) == "" {
		return nil, fmt.Errorf("memory_value cannot be empty")
	}
	return s.repo.Update(ctx, id, req)
}

func (s *MemoryService) Delete(ctx context.Context, id, userID string) error {
	existing, err := s.repo.GetByID(ctx, id)
	if err != nil {
		return fmt.Errorf("memory not found")
	}
	if existing.UserID != userID {
		return fmt.Errorf("memory not found")
	}
	return s.repo.SoftDelete(ctx, id)
}

func validateMemoryInput(category, key, value string) error {
	if !model.ValidMemoryCategories[category] {
		return fmt.Errorf("category must be one of: profile, preference, routine, project, instruction, other")
	}
	key = strings.TrimSpace(key)
	if key == "" || len(key) > 128 {
		return fmt.Errorf("memory_key must be 1–128 characters")
	}
	value = strings.TrimSpace(value)
	if value == "" || len(value) > 1024 {
		return fmt.Errorf("memory_value must be 1–1024 characters")
	}
	return nil
}
