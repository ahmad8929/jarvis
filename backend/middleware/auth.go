package middleware

import (
	"errors"
	"log"
	"net/http"
	"os"
	"strings"

	"github.com/ahmad/jarvis/backend/internal/auth"
	"github.com/gin-gonic/gin"
)

const (
	ContextUserID = "user_id"
	devSeedUserID = "00000000-0000-0000-0000-000000000001"
)

// RequireAuth validates the Bearer JWT in the Authorization header and stores
// the authenticated user ID in the Gin context under the key "user_id".
func RequireAuth(svc *auth.Service) gin.HandlerFunc {
	return func(c *gin.Context) {
		header := c.GetHeader("Authorization")
		if header == "" {
			c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "authorization header required"})
			return
		}
		if !strings.HasPrefix(header, "Bearer ") {
			c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "bearer token required"})
			return
		}
		tokenString := strings.TrimPrefix(header, "Bearer ")

		userID, err := svc.ValidateToken(tokenString)
		if err != nil {
			if errors.Is(err, auth.ErrTokenExpired) {
				c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "token expired"})
				return
			}
			c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "invalid token"})
			return
		}

		c.Set(ContextUserID, userID)
		c.Next()
	}
}

// GetUserID extracts the authenticated user ID from the Gin context.
func GetUserID(c *gin.Context) string {
	return c.GetString(ContextUserID)
}

// DevUserFallback is used only when JWT_SECRET is not configured.
// It reads X-User-ID header (for scripted dev clients) or falls back to the
// dev seed UUID so the app still functions during local development.
// NEVER use in production — it provides no security.
// Panics at startup if APP_ENV=production to prevent accidental exposure.
func DevUserFallback() gin.HandlerFunc {
	if os.Getenv("APP_ENV") == "production" {
		log.Fatal("FATAL: DevUserFallback cannot be used in production. Set JWT_SECRET to enable real authentication.")
	}
	return func(c *gin.Context) {
		userID := c.GetHeader("X-User-ID")
		if userID == "" {
			userID = devSeedUserID
		}
		c.Set(ContextUserID, userID)
		c.Next()
	}
}
