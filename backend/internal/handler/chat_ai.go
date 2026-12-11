package handler

import (
	"errors"
	"net/http"
	"strings"

	"github.com/ahmad/jarvis/backend/internal/model"
	"github.com/ahmad/jarvis/backend/internal/service"
	"github.com/ahmad/jarvis/backend/middleware"
	"github.com/gin-gonic/gin"
)

type ChatAIHandler struct {
	svc *service.ChatService
}

func NewChatAIHandler(svc *service.ChatService) *ChatAIHandler {
	return &ChatAIHandler{svc: svc}
}

// POST /api/v1/chat
// Requires Authorization: Bearer <access_token>.
// user_id is taken from the JWT claims — not from the request body.
func (h *ChatAIHandler) Chat(c *gin.Context) {
	userID := middleware.GetUserID(c)

	var req model.ChatAIRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "conversation_id and message are required"})
		return
	}

	// Override any user_id the client sent — the token is authoritative.
	req.UserID = userID

	req.Message = strings.TrimSpace(req.Message)
	if req.Message == "" {
		c.JSON(http.StatusBadRequest, gin.H{"error": "message cannot be empty"})
		return
	}
	if len(req.Message) > 4000 {
		c.JSON(http.StatusBadRequest, gin.H{"error": "message too long (max 4000 characters)"})
		return
	}

	resp, err := h.svc.ProcessMessage(
		c.Request.Context(),
		req.ConversationID,
		req.UserID,
		req.Message,
		req.UserTimezone,
		req.LocalContext,
	)
	if err != nil {
		msg := err.Error()

		if strings.HasPrefix(msg, "ai_error:") {
			parts := strings.SplitN(msg, "; user_message_id: ", 2)
			aiErr := strings.TrimPrefix(parts[0], "ai_error: ")
			userMsgID := ""
			if len(parts) == 2 {
				userMsgID = parts[1]
			}
			resp := gin.H{"error": aiErr}
			if userMsgID != "" {
				resp["user_message_id"] = userMsgID
			}
			c.JSON(http.StatusBadGateway, resp)
			return
		}

		if strings.Contains(msg, "conversation not found") || strings.Contains(msg, "does not belong") {
			c.JSON(http.StatusNotFound, gin.H{"error": "conversation not found"})
			return
		}

		if strings.Contains(msg, "GEMINI_API_KEY") {
			c.JSON(http.StatusServiceUnavailable, gin.H{"error": "AI service is not configured"})
			return
		}

		_ = errors.New(msg)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}

	c.JSON(http.StatusOK, resp)
}
