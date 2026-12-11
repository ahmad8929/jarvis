package handler

import (
	"net/http"
	"strings"

	"github.com/ahmad/jarvis/backend/internal/integration"
	"github.com/ahmad/jarvis/backend/internal/integration/oauth"
	"github.com/ahmad/jarvis/backend/middleware"
	"github.com/gin-gonic/gin"
)

// IntegrationHandler handles all /api/v1/integrations routes.
// All mutating routes require a valid JWT (applied at the router level).
type IntegrationHandler struct {
	svc *integration.Service
}

func NewIntegrationHandler(svc *integration.Service) *IntegrationHandler {
	return &IntegrationHandler{svc: svc}
}

// GET /api/v1/integrations/status
func (h *IntegrationHandler) Status(c *gin.Context) {
	userID := middleware.GetUserID(c)
	statuses, err := h.svc.StatusAll(c.Request.Context(), userID)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "could not load integration status"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"integrations": statuses})
}

// POST /api/v1/integrations/google/connect
// Body: {"provider":"gmail"|"google_calendar"}
func (h *IntegrationHandler) BeginGoogleConnect(c *gin.Context) {
	userID := middleware.GetUserID(c)
	var req struct {
		Provider string `json:"provider" binding:"required"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "provider required"})
		return
	}

	var scopes []string
	switch req.Provider {
	case integration.ProviderGmail:
		scopes = []string{oauth.ScopeGmail}
	case integration.ProviderCalendar:
		scopes = []string{oauth.ScopeCalendar}
	default:
		c.JSON(http.StatusBadRequest, gin.H{"error": "provider must be gmail or google_calendar"})
		return
	}

	authURL, err := h.svc.BeginGoogleAuth(c.Request.Context(), userID, req.Provider, scopes)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "could not build auth URL"})
		return
	}
	c.JSON(http.StatusOK, integration.AuthURLResponse{URL: authURL})
}

// GET /api/v1/integrations/google/callback?code=...&state=...
// Called by Google after the user grants authorization.
// This endpoint is NOT behind auth middleware — the browser follows the redirect.
func (h *IntegrationHandler) GoogleCallback(c *gin.Context) {
	code := c.Query("code")
	state := c.Query("state")
	errParam := c.Query("error")

	if errParam != "" {
		c.Redirect(http.StatusFound, "jarvis://oauth/result?success=false&error="+errParam)
		return
	}
	if code == "" || state == "" {
		c.JSON(http.StatusBadRequest, gin.H{"error": "code and state required"})
		return
	}

	if err := h.svc.HandleCallback(c.Request.Context(), state, code); err != nil {
		c.Redirect(http.StatusFound, "jarvis://oauth/result?success=false&error=callback_failed")
		return
	}

	c.Redirect(http.StatusFound, "jarvis://oauth/result?success=true")
}

// POST /api/v1/integrations/:provider/disconnect
func (h *IntegrationHandler) Disconnect(c *gin.Context) {
	userID := middleware.GetUserID(c)
	provider := c.Param("provider")

	if err := h.svc.Disconnect(c.Request.Context(), userID, provider); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "disconnect failed"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"message": provider + " disconnected"})
}

// POST /api/v1/integrations/weather/city
// Body: {"city":"London"}
func (h *IntegrationHandler) SetWeatherCity(c *gin.Context) {
	userID := middleware.GetUserID(c)
	var req struct {
		City string `json:"city" binding:"required"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "city required"})
		return
	}
	req.City = strings.TrimSpace(req.City)
	if req.City == "" {
		c.JSON(http.StatusBadRequest, gin.H{"error": "city cannot be empty"})
		return
	}
	if err := h.svc.SetWeatherCity(c.Request.Context(), userID, req.City); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "could not save city"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"message": "city saved"})
}
