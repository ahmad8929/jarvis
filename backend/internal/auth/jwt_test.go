package auth_test

import (
	"testing"
	"time"

	"github.com/ahmad/jarvis/backend/internal/auth"
)

const testSecret = "test-secret-for-unit-tests-only"
const testUserID = "00000000-0000-0000-0000-000000000099"

func TestGenerateAndValidateAccessToken(t *testing.T) {
	token, err := auth.GenerateAccessToken(testUserID, testSecret, 1*time.Hour)
	if err != nil {
		t.Fatalf("GenerateAccessToken: %v", err)
	}
	if token == "" {
		t.Fatal("expected non-empty token")
	}

	got, err := auth.ValidateAccessToken(token, testSecret)
	if err != nil {
		t.Fatalf("ValidateAccessToken: %v", err)
	}
	if got != testUserID {
		t.Errorf("userID: got %q, want %q", got, testUserID)
	}
}

func TestExpiredToken(t *testing.T) {
	// Create a token that is already expired.
	token, err := auth.GenerateAccessToken(testUserID, testSecret, -1*time.Second)
	if err != nil {
		t.Fatalf("GenerateAccessToken: %v", err)
	}

	_, err = auth.ValidateAccessToken(token, testSecret)
	if err == nil {
		t.Fatal("expected error for expired token")
	}
	if err != auth.ErrTokenExpired {
		t.Errorf("expected ErrTokenExpired, got %v", err)
	}
}

func TestWrongSecret(t *testing.T) {
	token, err := auth.GenerateAccessToken(testUserID, testSecret, 1*time.Hour)
	if err != nil {
		t.Fatalf("GenerateAccessToken: %v", err)
	}

	_, err = auth.ValidateAccessToken(token, "wrong-secret")
	if err == nil {
		t.Fatal("expected error for wrong secret")
	}
}

func TestMissingSecret(t *testing.T) {
	_, err := auth.GenerateAccessToken(testUserID, "", 1*time.Hour)
	if err != auth.ErrSecretMissing {
		t.Errorf("expected ErrSecretMissing, got %v", err)
	}

	_, err = auth.ValidateAccessToken("any-token", "")
	if err != auth.ErrSecretMissing {
		t.Errorf("expected ErrSecretMissing, got %v", err)
	}
}

func TestHashToken(t *testing.T) {
	h1 := auth.HashToken("my-token")
	h2 := auth.HashToken("my-token")
	if h1 != h2 {
		t.Error("HashToken is not deterministic")
	}
	if auth.HashToken("token-a") == auth.HashToken("token-b") {
		t.Error("HashToken collision for different inputs")
	}
	if len(h1) != 64 {
		t.Errorf("expected 64-char SHA-256 hex, got %d", len(h1))
	}
}

func TestGenerateRefreshToken(t *testing.T) {
	t1, err := auth.GenerateRefreshToken()
	if err != nil {
		t.Fatalf("GenerateRefreshToken: %v", err)
	}
	t2, err := auth.GenerateRefreshToken()
	if err != nil {
		t.Fatalf("GenerateRefreshToken: %v", err)
	}
	if t1 == t2 {
		t.Error("GenerateRefreshToken returned identical tokens")
	}
	if len(t1) != 64 { // 32 bytes hex-encoded
		t.Errorf("expected 64-char hex token, got %d", len(t1))
	}
}
