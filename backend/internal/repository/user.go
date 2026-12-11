package repository

import (
	"context"
	"fmt"
	"time"

	"github.com/ahmad/jarvis/backend/database"
	"github.com/ahmad/jarvis/backend/internal/model"
)

type UserRepository struct {
	db *database.DB
}

func NewUserRepository(db *database.DB) *UserRepository {
	return &UserRepository{db: db}
}

// Create inserts a new user with a hashed password.
func (r *UserRepository) Create(ctx context.Context, name, email, passwordHash string) (*model.User, error) {
	const q = `
		INSERT INTO users (name, email, password_hash)
		VALUES ($1, $2, $3)
		RETURNING id, name, email, created_at, updated_at`
	row := r.db.Pool.QueryRow(ctx, q, name, email, passwordHash)
	var u model.User
	var emailPtr *string
	if err := row.Scan(&u.ID, &u.Name, &emailPtr, &u.CreatedAt, &u.UpdatedAt); err != nil {
		return nil, fmt.Errorf("create user: %w", err)
	}
	u.Email = emailPtr
	return &u, nil
}

// GetByEmail returns a user and their password hash by email address.
func (r *UserRepository) GetByEmail(ctx context.Context, email string) (*model.User, string, error) {
	const q = `
		SELECT id, name, email, password_hash, created_at, updated_at
		FROM users WHERE email = $1`
	row := r.db.Pool.QueryRow(ctx, q, email)
	var u model.User
	var emailPtr *string
	var hash *string
	if err := row.Scan(&u.ID, &u.Name, &emailPtr, &hash, &u.CreatedAt, &u.UpdatedAt); err != nil {
		return nil, "", fmt.Errorf("user not found")
	}
	u.Email = emailPtr
	if hash == nil {
		return nil, "", fmt.Errorf("user not found")
	}
	return &u, *hash, nil
}

// GetByID returns a user by primary key.
func (r *UserRepository) GetByID(ctx context.Context, id string) (*model.User, error) {
	const q = `SELECT id, name, email, created_at, updated_at FROM users WHERE id = $1`
	row := r.db.Pool.QueryRow(ctx, q, id)
	var u model.User
	var emailPtr *string
	if err := row.Scan(&u.ID, &u.Name, &emailPtr, &u.CreatedAt, &u.UpdatedAt); err != nil {
		return nil, fmt.Errorf("user not found")
	}
	u.Email = emailPtr
	return &u, nil
}

// SaveRefreshToken stores the hash of a refresh token with its expiry.
func (r *UserRepository) SaveRefreshToken(ctx context.Context, userID, tokenHash string, expiresAt time.Time) error {
	const q = `
		INSERT INTO refresh_tokens (user_id, token_hash, expires_at)
		VALUES ($1, $2, $3)`
	if _, err := r.db.Pool.Exec(ctx, q, userID, tokenHash, expiresAt); err != nil {
		return fmt.Errorf("save refresh token: %w", err)
	}
	return nil
}

// GetRefreshToken looks up a refresh token by its hash and checks expiry.
// Returns the owning user_id on success.
func (r *UserRepository) GetRefreshToken(ctx context.Context, tokenHash string) (string, error) {
	const q = `
		SELECT user_id FROM refresh_tokens
		WHERE token_hash = $1 AND expires_at > NOW()`
	var userID string
	if err := r.db.Pool.QueryRow(ctx, q, tokenHash).Scan(&userID); err != nil {
		return "", fmt.Errorf("refresh token not found or expired")
	}
	return userID, nil
}

// DeleteRefreshToken removes a specific token (logout).
func (r *UserRepository) DeleteRefreshToken(ctx context.Context, tokenHash string) error {
	const q = `DELETE FROM refresh_tokens WHERE token_hash = $1`
	_, err := r.db.Pool.Exec(ctx, q, tokenHash)
	return err
}

// DeleteAllRefreshTokens removes all tokens for a user (revoke all sessions).
func (r *UserRepository) DeleteAllRefreshTokens(ctx context.Context, userID string) error {
	const q = `DELETE FROM refresh_tokens WHERE user_id = $1`
	_, err := r.db.Pool.Exec(ctx, q, userID)
	return err
}

// PruneExpiredRefreshTokens deletes expired tokens (call periodically).
func (r *UserRepository) PruneExpiredRefreshTokens(ctx context.Context) error {
	const q = `DELETE FROM refresh_tokens WHERE expires_at <= NOW()`
	_, err := r.db.Pool.Exec(ctx, q)
	return err
}
