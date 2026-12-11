package repository

import (
	"context"
	"fmt"
	"time"

	"github.com/ahmad/jarvis/backend/database"
	"github.com/ahmad/jarvis/backend/internal/model"
)

type MemoryRepository struct {
	db *database.DB
}

func NewMemoryRepository(db *database.DB) *MemoryRepository {
	return &MemoryRepository{db: db}
}

func (r *MemoryRepository) scanMemory(row interface {
	Scan(...any) error
}) (*model.Memory, error) {
	var m model.Memory
	err := row.Scan(
		&m.ID, &m.UserID, &m.Category, &m.MemoryKey, &m.MemoryValue,
		&m.Source, &m.Confidence, &m.IsActive,
		&m.CreatedAt, &m.UpdatedAt, &m.LastUsedAt,
	)
	return &m, err
}

// Upsert inserts or updates a memory by (user_id, memory_key).
// If the key already exists and is active, the value and metadata are updated.
// If the key exists but is inactive, it is reactivated with the new value.
func (r *MemoryRepository) Upsert(ctx context.Context, userID, category, key, value, source string, confidence *float64) (*model.Memory, error) {
	var m model.Memory
	err := r.db.Pool.QueryRow(ctx,
		`INSERT INTO memories (user_id, category, memory_key, memory_value, source, confidence)
		 VALUES ($1, $2, $3, $4, $5, $6)
		 ON CONFLICT (user_id, memory_key) WHERE is_active = TRUE
		 DO UPDATE SET
		   category    = EXCLUDED.category,
		   memory_value = EXCLUDED.memory_value,
		   source       = EXCLUDED.source,
		   confidence   = EXCLUDED.confidence,
		   updated_at   = NOW()
		 RETURNING id, user_id, category, memory_key, memory_value, source, confidence, is_active, created_at, updated_at, last_used_at`,
		userID, category, key, value, source, confidence,
	).Scan(
		&m.ID, &m.UserID, &m.Category, &m.MemoryKey, &m.MemoryValue,
		&m.Source, &m.Confidence, &m.IsActive,
		&m.CreatedAt, &m.UpdatedAt, &m.LastUsedAt,
	)
	if err != nil {
		return nil, fmt.Errorf("upsert memory: %w", err)
	}
	return &m, nil
}

func (r *MemoryRepository) GetByID(ctx context.Context, id string) (*model.Memory, error) {
	var m model.Memory
	err := r.db.Pool.QueryRow(ctx,
		`SELECT id, user_id, category, memory_key, memory_value, source, confidence, is_active, created_at, updated_at, last_used_at
		 FROM memories WHERE id = $1`,
		id,
	).Scan(
		&m.ID, &m.UserID, &m.Category, &m.MemoryKey, &m.MemoryValue,
		&m.Source, &m.Confidence, &m.IsActive,
		&m.CreatedAt, &m.UpdatedAt, &m.LastUsedAt,
	)
	if err != nil {
		return nil, fmt.Errorf("get memory: %w", err)
	}
	return &m, nil
}

// ListByUser returns all active memories for a user, ordered by most recently used.
func (r *MemoryRepository) ListByUser(ctx context.Context, userID string) ([]model.Memory, error) {
	rows, err := r.db.Pool.Query(ctx,
		`SELECT id, user_id, category, memory_key, memory_value, source, confidence, is_active, created_at, updated_at, last_used_at
		 FROM memories
		 WHERE user_id = $1 AND is_active = TRUE
		 ORDER BY last_used_at DESC NULLS LAST, updated_at DESC`,
		userID,
	)
	if err != nil {
		return nil, fmt.Errorf("list memories: %w", err)
	}
	defer rows.Close()

	var mems []model.Memory
	for rows.Next() {
		var m model.Memory
		if err := rows.Scan(
			&m.ID, &m.UserID, &m.Category, &m.MemoryKey, &m.MemoryValue,
			&m.Source, &m.Confidence, &m.IsActive,
			&m.CreatedAt, &m.UpdatedAt, &m.LastUsedAt,
		); err != nil {
			return nil, fmt.Errorf("scan memory: %w", err)
		}
		mems = append(mems, m)
	}
	if mems == nil {
		mems = []model.Memory{}
	}
	return mems, rows.Err()
}

// ListForContext returns active memories for a user, capped to a limit for Gemini context injection.
func (r *MemoryRepository) ListForContext(ctx context.Context, userID string, limit int) ([]model.Memory, error) {
	rows, err := r.db.Pool.Query(ctx,
		`SELECT id, user_id, category, memory_key, memory_value, source, confidence, is_active, created_at, updated_at, last_used_at
		 FROM memories
		 WHERE user_id = $1 AND is_active = TRUE
		 ORDER BY last_used_at DESC NULLS LAST, updated_at DESC
		 LIMIT $2`,
		userID, limit,
	)
	if err != nil {
		return nil, fmt.Errorf("list memories for context: %w", err)
	}
	defer rows.Close()

	var mems []model.Memory
	for rows.Next() {
		var m model.Memory
		if err := rows.Scan(
			&m.ID, &m.UserID, &m.Category, &m.MemoryKey, &m.MemoryValue,
			&m.Source, &m.Confidence, &m.IsActive,
			&m.CreatedAt, &m.UpdatedAt, &m.LastUsedAt,
		); err != nil {
			return nil, fmt.Errorf("scan memory: %w", err)
		}
		mems = append(mems, m)
	}
	if mems == nil {
		mems = []model.Memory{}
	}
	return mems, rows.Err()
}

// Search does a full-text search on memory_key + memory_value for a user.
func (r *MemoryRepository) Search(ctx context.Context, userID, query string) ([]model.Memory, error) {
	rows, err := r.db.Pool.Query(ctx,
		`SELECT id, user_id, category, memory_key, memory_value, source, confidence, is_active, created_at, updated_at, last_used_at
		 FROM memories
		 WHERE user_id = $1
		   AND is_active = TRUE
		   AND to_tsvector('english', memory_key || ' ' || memory_value) @@ plainto_tsquery('english', $2)
		 ORDER BY last_used_at DESC NULLS LAST`,
		userID, query,
	)
	if err != nil {
		return nil, fmt.Errorf("search memories: %w", err)
	}
	defer rows.Close()

	var mems []model.Memory
	for rows.Next() {
		var m model.Memory
		if err := rows.Scan(
			&m.ID, &m.UserID, &m.Category, &m.MemoryKey, &m.MemoryValue,
			&m.Source, &m.Confidence, &m.IsActive,
			&m.CreatedAt, &m.UpdatedAt, &m.LastUsedAt,
		); err != nil {
			return nil, fmt.Errorf("scan memory: %w", err)
		}
		mems = append(mems, m)
	}
	if mems == nil {
		mems = []model.Memory{}
	}
	return mems, rows.Err()
}

// Update applies partial updates to a memory.
func (r *MemoryRepository) Update(ctx context.Context, id string, req *model.UpdateMemoryRequest) (*model.Memory, error) {
	var m model.Memory
	err := r.db.Pool.QueryRow(ctx,
		`UPDATE memories SET
		   category     = COALESCE($2, category),
		   memory_value = COALESCE($3, memory_value),
		   is_active    = COALESCE($4, is_active),
		   confidence   = COALESCE($5, confidence),
		   updated_at   = NOW()
		 WHERE id = $1
		 RETURNING id, user_id, category, memory_key, memory_value, source, confidence, is_active, created_at, updated_at, last_used_at`,
		id, req.Category, req.MemoryValue, req.IsActive, req.Confidence,
	).Scan(
		&m.ID, &m.UserID, &m.Category, &m.MemoryKey, &m.MemoryValue,
		&m.Source, &m.Confidence, &m.IsActive,
		&m.CreatedAt, &m.UpdatedAt, &m.LastUsedAt,
	)
	if err != nil {
		return nil, fmt.Errorf("update memory: %w", err)
	}
	return &m, nil
}

// SoftDelete sets is_active = false. The row is preserved for audit purposes.
func (r *MemoryRepository) SoftDelete(ctx context.Context, id string) error {
	tag, err := r.db.Pool.Exec(ctx,
		`UPDATE memories SET is_active = FALSE, updated_at = NOW() WHERE id = $1`,
		id,
	)
	if err != nil {
		return fmt.Errorf("delete memory: %w", err)
	}
	if tag.RowsAffected() == 0 {
		return fmt.Errorf("memory not found")
	}
	return nil
}

// TouchLastUsed stamps last_used_at without blocking the caller.
func (r *MemoryRepository) TouchLastUsed(ctx context.Context, ids []string) {
	if len(ids) == 0 {
		return
	}
	now := time.Now()
	for _, id := range ids {
		_, _ = r.db.Pool.Exec(ctx,
			`UPDATE memories SET last_used_at = $2 WHERE id = $1`,
			id, now,
		)
	}
}
