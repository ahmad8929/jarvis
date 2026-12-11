package handler

import (
	"net/http"

	"github.com/ahmad/jarvis/backend/internal/model"
	"github.com/ahmad/jarvis/backend/internal/service"
	"github.com/ahmad/jarvis/backend/middleware"
	"github.com/gin-gonic/gin"
)

type ConversationHandler struct {
	svc *service.ConversationService
}

func NewConversationHandler(svc *service.ConversationService) *ConversationHandler {
	return &ConversationHandler{svc: svc}
}

// GET /api/v1/conversations
func (h *ConversationHandler) List(c *gin.Context) {
	userID := middleware.GetUserID(c)
	convs, err := h.svc.ListConversations(c.Request.Context(), userID)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"conversations": convs})
}

// POST /api/v1/conversations
func (h *ConversationHandler) Create(c *gin.Context) {
	userID := middleware.GetUserID(c)
	var req struct {
		Title string `json:"title"`
	}
	_ = c.ShouldBindJSON(&req) // title is optional

	conv, err := h.svc.CreateConversation(c.Request.Context(), userID, req.Title)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}
	c.JSON(http.StatusCreated, conv)
}

// GET /api/v1/conversations/:id/messages
func (h *ConversationHandler) ListMessages(c *gin.Context) {
	userID := middleware.GetUserID(c)
	id := c.Param("id")

	// Ownership check: verify conversation belongs to authenticated user.
	if err := h.svc.VerifyOwnership(c.Request.Context(), id, userID); err != nil {
		c.JSON(http.StatusNotFound, gin.H{"error": "conversation not found"})
		return
	}

	msgs, err := h.svc.GetMessages(c.Request.Context(), id)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"messages": msgs})
}

// POST /api/v1/conversations/:id/messages
func (h *ConversationHandler) AddMessage(c *gin.Context) {
	userID := middleware.GetUserID(c)
	id := c.Param("id")

	if err := h.svc.VerifyOwnership(c.Request.Context(), id, userID); err != nil {
		c.JSON(http.StatusNotFound, gin.H{"error": "conversation not found"})
		return
	}

	var req model.CreateMessageRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}

	msg, err := h.svc.AddMessage(c.Request.Context(), id, req.Role, req.Content)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}
	c.JSON(http.StatusCreated, msg)
}
