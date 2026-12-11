package middleware_test

import (
	"net/http"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/ahmad/jarvis/backend/internal/auth"
	"github.com/ahmad/jarvis/backend/middleware"
	"github.com/gin-gonic/gin"
)

func init() {
	gin.SetMode(gin.TestMode)
}

func makeAuthService() *auth.Service {
	return auth.NewService(nil, "test-secret-key-for-middleware-tests", time.Hour, 30*24*time.Hour)
}

func TestRequireAuth_MissingHeader(t *testing.T) {
	r := gin.New()
	svc := makeAuthService()
	r.GET("/test", middleware.RequireAuth(svc), func(c *gin.Context) {
		c.Status(http.StatusOK)
	})

	w := httptest.NewRecorder()
	req := httptest.NewRequest("GET", "/test", nil)
	r.ServeHTTP(w, req)

	if w.Code != http.StatusUnauthorized {
		t.Errorf("expected 401, got %d", w.Code)
	}
}

func TestRequireAuth_InvalidToken(t *testing.T) {
	r := gin.New()
	svc := makeAuthService()
	r.GET("/test", middleware.RequireAuth(svc), func(c *gin.Context) {
		c.Status(http.StatusOK)
	})

	w := httptest.NewRecorder()
	req := httptest.NewRequest("GET", "/test", nil)
	req.Header.Set("Authorization", "Bearer not-a-valid-jwt")
	r.ServeHTTP(w, req)

	if w.Code != http.StatusUnauthorized {
		t.Errorf("expected 401, got %d", w.Code)
	}
}

func TestRequireAuth_ValidToken(t *testing.T) {
	r := gin.New()
	svc := makeAuthService()

	token, err := auth.GenerateAccessToken("user-123", "test-secret-key-for-middleware-tests", time.Hour)
	if err != nil {
		t.Fatalf("GenerateAccessToken: %v", err)
	}

	var capturedUserID string
	r.GET("/test", middleware.RequireAuth(svc), func(c *gin.Context) {
		capturedUserID = middleware.GetUserID(c)
		c.Status(http.StatusOK)
	})

	w := httptest.NewRecorder()
	req := httptest.NewRequest("GET", "/test", nil)
	req.Header.Set("Authorization", "Bearer "+token)
	r.ServeHTTP(w, req)

	if w.Code != http.StatusOK {
		t.Errorf("expected 200, got %d", w.Code)
	}
	if capturedUserID != "user-123" {
		t.Errorf("userID: got %q, want %q", capturedUserID, "user-123")
	}
}

func TestRequireAuth_ExpiredToken(t *testing.T) {
	r := gin.New()
	svc := makeAuthService()

	token, err := auth.GenerateAccessToken("user-123", "test-secret-key-for-middleware-tests", -time.Second)
	if err != nil {
		t.Fatalf("GenerateAccessToken: %v", err)
	}

	r.GET("/test", middleware.RequireAuth(svc), func(c *gin.Context) {
		c.Status(http.StatusOK)
	})

	w := httptest.NewRecorder()
	req := httptest.NewRequest("GET", "/test", nil)
	req.Header.Set("Authorization", "Bearer "+token)
	r.ServeHTTP(w, req)

	if w.Code != http.StatusUnauthorized {
		t.Errorf("expected 401 for expired token, got %d", w.Code)
	}
}

func TestDevUserFallback_Default(t *testing.T) {
	r := gin.New()
	var capturedID string
	r.GET("/test", middleware.DevUserFallback(), func(c *gin.Context) {
		capturedID = middleware.GetUserID(c)
		c.Status(http.StatusOK)
	})

	w := httptest.NewRecorder()
	req := httptest.NewRequest("GET", "/test", nil)
	r.ServeHTTP(w, req)

	if capturedID == "" {
		t.Error("expected dev fallback user ID to be set")
	}
}
