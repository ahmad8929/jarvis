package auth

import (
	"context"
	"fmt"
	"strings"
	"time"

	"github.com/ahmad/jarvis/backend/internal/model"
	"github.com/ahmad/jarvis/backend/internal/repository"
	"golang.org/x/crypto/bcrypt"
)

const bcryptCost = 12

// TokenPair holds a short-lived access token and a long-lived refresh token.
type TokenPair struct {
	AccessToken  string `json:"access_token"`
	RefreshToken string `json:"refresh_token"`
	ExpiresIn    int    `json:"expires_in"` // seconds
}

// Service handles registration, login, and token management.
type Service struct {
	users          *repository.UserRepository
	jwtSecret      string
	accessExpiry   time.Duration
	refreshExpiry  time.Duration
}

func NewService(
	users *repository.UserRepository,
	jwtSecret string,
	accessExpiry, refreshExpiry time.Duration,
) *Service {
	return &Service{
		users:         users,
		jwtSecret:     jwtSecret,
		accessExpiry:  accessExpiry,
		refreshExpiry: refreshExpiry,
	}
}

// Register creates a new user account.
func (s *Service) Register(ctx context.Context, name, email, password string) (*model.User, error) {
	email = strings.ToLower(strings.TrimSpace(email))
	name  = strings.TrimSpace(name)

	if err := validateRegistration(name, email, password); err != nil {
		return nil, err
	}

	hash, err := bcrypt.GenerateFromPassword([]byte(password), bcryptCost)
	if err != nil {
		return nil, fmt.Errorf("hash password: %w", err)
	}

	user, err := s.users.Create(ctx, name, email, string(hash))
	if err != nil {
		if strings.Contains(err.Error(), "unique") || strings.Contains(err.Error(), "duplicate") {
			return nil, fmt.Errorf("email already registered")
		}
		return nil, fmt.Errorf("create user: %w", err)
	}
	return user, nil
}

// Login verifies credentials and returns a token pair.
func (s *Service) Login(ctx context.Context, email, password string) (*model.User, *TokenPair, error) {
	email = strings.ToLower(strings.TrimSpace(email))

	user, hash, err := s.users.GetByEmail(ctx, email)
	if err != nil {
		return nil, nil, fmt.Errorf("invalid email or password")
	}

	if err := bcrypt.CompareHashAndPassword([]byte(hash), []byte(password)); err != nil {
		return nil, nil, fmt.Errorf("invalid email or password")
	}

	pair, err := s.issueTokenPair(ctx, user.ID)
	if err != nil {
		return nil, nil, err
	}
	return user, pair, nil
}

// Refresh validates a refresh token and issues a new pair (token rotation).
func (s *Service) Refresh(ctx context.Context, refreshToken string) (*TokenPair, error) {
	tokenHash := HashToken(refreshToken)
	userID, err := s.users.GetRefreshToken(ctx, tokenHash)
	if err != nil {
		return nil, fmt.Errorf("invalid or expired refresh token")
	}

	// Rotate: delete old token before issuing new one.
	_ = s.users.DeleteRefreshToken(ctx, tokenHash)

	return s.issueTokenPair(ctx, userID)
}

// Logout revokes the given refresh token.
func (s *Service) Logout(ctx context.Context, refreshToken string) error {
	tokenHash := HashToken(refreshToken)
	return s.users.DeleteRefreshToken(ctx, tokenHash)
}

// ValidateToken delegates to the JWT package.
func (s *Service) ValidateToken(tokenString string) (string, error) {
	return ValidateAccessToken(tokenString, s.jwtSecret)
}

func (s *Service) issueTokenPair(ctx context.Context, userID string) (*TokenPair, error) {
	accessToken, err := GenerateAccessToken(userID, s.jwtSecret, s.accessExpiry)
	if err != nil {
		return nil, fmt.Errorf("generate access token: %w", err)
	}

	rawRefresh, err := GenerateRefreshToken()
	if err != nil {
		return nil, fmt.Errorf("generate refresh token: %w", err)
	}

	expiresAt := time.Now().Add(s.refreshExpiry)
	if err := s.users.SaveRefreshToken(ctx, userID, HashToken(rawRefresh), expiresAt); err != nil {
		return nil, fmt.Errorf("save refresh token: %w", err)
	}

	return &TokenPair{
		AccessToken:  accessToken,
		RefreshToken: rawRefresh,
		ExpiresIn:    int(s.accessExpiry.Seconds()),
	}, nil
}

func validateRegistration(name, email, password string) error {
	if len(name) < 1 || len(name) > 100 {
		return fmt.Errorf("name must be between 1 and 100 characters")
	}
	if !strings.Contains(email, "@") || len(email) < 3 || len(email) > 254 {
		return fmt.Errorf("invalid email address")
	}
	if len(password) < 8 {
		return fmt.Errorf("password must be at least 8 characters")
	}
	if len(password) > 128 {
		return fmt.Errorf("password must be at most 128 characters")
	}
	return nil
}
