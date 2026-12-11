package handler

import (
	"net/http"

	"github.com/ahmad/jarvis/backend/internal/model"
	"github.com/ahmad/jarvis/backend/internal/service"
	"github.com/ahmad/jarvis/backend/middleware"
	"github.com/gin-gonic/gin"
)

// MemoryHandler exposes CRUD + search for user memories.
// All endpoints require a valid JWT; user_id comes from the token, not the request.
type MemoryHandler struct {
	svc *service.MemoryService
}

func NewMemoryHandler(svc *service.MemoryService) *MemoryHandler {
	return &MemoryHandler{svc: svc}
}

// GET /api/v1/memories
func (h *MemoryHandler) List(c *gin.Context) {
	userID := middleware.GetUserID(c)
	mems, err := h.svc.List(c.Request.Context(), userID)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"memories": mems})
}

// GET /api/v1/memories/search?q=...
func (h *MemoryHandler) Search(c *gin.Context) {
	userID := middleware.GetUserID(c)
	query := c.Query("q")
	if query == "" {
		c.JSON(http.StatusBadRequest, gin.H{"error": "q (search query) is required"})
		return
	}
	mems, err := h.svc.Search(c.Request.Context(), userID, query)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"memories": mems})
}

// POST /api/v1/memories
func (h *MemoryHandler) Create(c *gin.Context) {
	userID := middleware.GetUserID(c)
	var req model.CreateMemoryRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	// Force user_id from auth context — ignore any value in the request body.
	req.UserID = userID

	mem, err := h.svc.Create(c.Request.Context(), &req)
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	c.JSON(http.StatusCreated, mem)
}

// PATCH /api/v1/memories/:id
func (h *MemoryHandler) Update(c *gin.Context) {
	userID := middleware.GetUserID(c)
	id := c.Param("id")

	var req model.UpdateMemoryRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}

	mem, err := h.svc.Update(c.Request.Context(), id, userID, &req)
	if err != nil {
		if err.Error() == "memory not found" {
			c.JSON(http.StatusNotFound, gin.H{"error": "memory not found"})
			return
		}
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}
	c.JSON(http.StatusOK, mem)
}

// DELETE /api/v1/memories/:id
func (h *MemoryHandler) Delete(c *gin.Context) {
	userID := middleware.GetUserID(c)
	id := c.Param("id")

	if err := h.svc.Delete(c.Request.Context(), id, userID); err != nil {
		if err.Error() == "memory not found" {
			c.JSON(http.StatusNotFound, gin.H{"error": "memory not found"})
			return
		}
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"deleted": true})
}
