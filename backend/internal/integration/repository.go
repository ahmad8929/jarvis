package integration

import (
	"context"
	"encoding/json"
	"fmt"
	"time"

	"github.com/ahmad/jarvis/backend/database"
)

type Repository struct {
	db *database.DB
}

func NewRepository(db *database.DB) *Repository {
	return &Repository{db: db}
}

// Upsert creates or replaces the integration row for (userID, provider).
// Only the fields that are non-nil are written.
func (r *Repository) Upsert(ctx context.Context, ig *Integration) error {
	configJSON, err := json.Marshal(ig.Config)
	if err != nil {
		return fmt.Errorf("marshal config: %w", err)
	}
	_, err = r.db.Pool.Exec(ctx, `
		INSERT INTO integrations
			(user_id, provider, status, access_token_enc, refresh_token_enc,
			 expires_at, scopes, oauth_state, config, last_error, updated_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,NOW())
		ON CONFLICT (user_id, provider) DO UPDATE SET
			status            = EXCLUDED.status,
			access_token_enc  = COALESCE(EXCLUDED.access_token_enc,  integrations.access_token_enc),
			refresh_token_enc = COALESCE(EXCLUDED.refresh_token_enc, integrations.refresh_token_enc),
			expires_at        = COALESCE(EXCLUDED.expires_at,        integrations.expires_at),
			scopes            = COALESCE(EXCLUDED.scopes,            integrations.scopes),
			oauth_state       = EXCLUDED.oauth_state,
			config            = EXCLUDED.config,
			last_error        = EXCLUDED.last_error,
			updated_at        = NOW()`,
		ig.UserID, ig.Provider, ig.Status,
		ig.AccessTokenEnc, ig.RefreshTokenEnc,
		ig.ExpiresAt, ig.Scopes, ig.OAuthState,
		string(configJSON), ig.LastError,
	)
	return err
}

// GetByUserAndProvider fetches one integration row or returns nil if not found.
func (r *Repository) GetByUserAndProvider(ctx context.Context, userID, provider string) (*Integration, error) {
	row := r.db.Pool.QueryRow(ctx, `
		SELECT id, user_id, provider, status, access_token_enc, refresh_token_enc,
		       expires_at, scopes, oauth_state, config, last_error, created_at, updated_at
		FROM integrations
		WHERE user_id = $1 AND provider = $2`, userID, provider)

	ig := &Integration{}
	var configJSON string
	err := row.Scan(
		&ig.ID, &ig.UserID, &ig.Provider, &ig.Status,
		&ig.AccessTokenEnc, &ig.RefreshTokenEnc,
		&ig.ExpiresAt, &ig.Scopes, &ig.OAuthState,
		&configJSON, &ig.LastError,
		&ig.CreatedAt, &ig.UpdatedAt,
	)
	if err != nil {
		return nil, err
	}
	ig.Config = make(map[string]any)
	_ = json.Unmarshal([]byte(configJSON), &ig.Config)
	return ig, nil
}

// GetByState finds the integration whose oauth_state matches, for callback validation.
func (r *Repository) GetByState(ctx context.Context, state string) (*Integration, error) {
	row := r.db.Pool.QueryRow(ctx, `
		SELECT id, user_id, provider, status, access_token_enc, refresh_token_enc,
		       expires_at, scopes, oauth_state, config, last_error, created_at, updated_at
		FROM integrations
		WHERE oauth_state = $1`, state)

	ig := &Integration{}
	var configJSON string
	err := row.Scan(
		&ig.ID, &ig.UserID, &ig.Provider, &ig.Status,
		&ig.AccessTokenEnc, &ig.RefreshTokenEnc,
		&ig.ExpiresAt, &ig.Scopes, &ig.OAuthState,
		&configJSON, &ig.LastError,
		&ig.CreatedAt, &ig.UpdatedAt,
	)
	if err != nil {
		return nil, err
	}
	ig.Config = make(map[string]any)
	_ = json.Unmarshal([]byte(configJSON), &ig.Config)
	return ig, nil
}

// ListByUser returns all integrations for a user.
func (r *Repository) ListByUser(ctx context.Context, userID string) ([]*Integration, error) {
	rows, err := r.db.Pool.Query(ctx, `
		SELECT id, user_id, provider, status, access_token_enc, refresh_token_enc,
		       expires_at, scopes, oauth_state, config, last_error, created_at, updated_at
		FROM integrations WHERE user_id = $1 ORDER BY provider`, userID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var list []*Integration
	for rows.Next() {
		ig := &Integration{}
		var configJSON string
		if err := rows.Scan(
			&ig.ID, &ig.UserID, &ig.Provider, &ig.Status,
			&ig.AccessTokenEnc, &ig.RefreshTokenEnc,
			&ig.ExpiresAt, &ig.Scopes, &ig.OAuthState,
			&configJSON, &ig.LastError,
			&ig.CreatedAt, &ig.UpdatedAt,
		); err != nil {
			return nil, err
		}
		ig.Config = make(map[string]any)
		_ = json.Unmarshal([]byte(configJSON), &ig.Config)
		list = append(list, ig)
	}
	return list, rows.Err()
}

// Disconnect clears all tokens and sets status to disconnected.
func (r *Repository) Disconnect(ctx context.Context, userID, provider string) error {
	_, err := r.db.Pool.Exec(ctx, `
		UPDATE integrations
		SET status = $1, access_token_enc = NULL, refresh_token_enc = NULL,
		    expires_at = NULL, scopes = NULL, oauth_state = NULL,
		    last_error = NULL, updated_at = NOW()
		WHERE user_id = $2 AND provider = $3`,
		StatusDisconnected, userID, provider)
	return err
}

// SetError marks the integration as errored without touching tokens.
func (r *Repository) SetError(ctx context.Context, userID, provider, errMsg string) {
	_, _ = r.db.Pool.Exec(ctx, `
		UPDATE integrations SET status = $1, last_error = $2, updated_at = NOW()
		WHERE user_id = $3 AND provider = $4`,
		StatusError, errMsg, userID, provider)
}

// UpdateTokens saves fresh access/refresh tokens and their expiry.
func (r *Repository) UpdateTokens(ctx context.Context, userID, provider string,
	accessEnc, refreshEnc *string, expiresAt *time.Time) error {
	_, err := r.db.Pool.Exec(ctx, `
		UPDATE integrations
		SET status = $1, access_token_enc = $2, refresh_token_enc = COALESCE($3, refresh_token_enc),
		    expires_at = $4, last_error = NULL, updated_at = NOW()
		WHERE user_id = $5 AND provider = $6`,
		StatusConnected, accessEnc, refreshEnc, expiresAt, userID, provider)
	return err
}
