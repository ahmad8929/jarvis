package routes

import (
	"github.com/ahmad/jarvis/backend/database"
	"github.com/ahmad/jarvis/backend/internal/ai"
	"github.com/ahmad/jarvis/backend/internal/auth"
	"github.com/ahmad/jarvis/backend/internal/handler"
	"github.com/ahmad/jarvis/backend/internal/integration"
	"github.com/ahmad/jarvis/backend/internal/repository"
	"github.com/ahmad/jarvis/backend/internal/service"
	"github.com/ahmad/jarvis/backend/middleware"
	"github.com/gin-gonic/gin"
)

func Register(
	r *gin.Engine,
	db *database.DB,
	gemini *ai.Client,
	historyLimit int,
	integrationSvc *integration.Service,
	authSvc *auth.Service,
) {
	// Health — public
	r.GET("/health", handler.Health)
	r.GET("/health/db", handler.HealthDB(db))

	v1 := r.Group("/api/v1")

	// Legacy test endpoint — preserved for backward compatibility
	v1.POST("/chat/test", handler.ChatTest)

	// Auth endpoints — public (no JWT required)
	if authSvc != nil {
		authH := handler.NewAuthHandler(authSvc)
		authGroup := v1.Group("/auth")
		{
			authGroup.POST("/register", authH.Register)
			authGroup.POST("/login", authH.Login)
			authGroup.POST("/refresh", authH.Refresh)
			authGroup.POST("/logout", authH.Logout)
		}
	}

	// All other routes require a database connection.
	if db == nil {
		return
	}

	convRepo := repository.NewConversationRepository(db)
	memRepo := repository.NewMemoryRepository(db)

	// Protected routes — require a valid JWT when auth is configured.
	// In development (no JWT_SECRET), a fallback middleware reads X-User-ID header
	// or uses the dev seed UUID so existing tooling still works.
	protected := v1.Group("")
	if authSvc != nil {
		protected.Use(middleware.RequireAuth(authSvc))
	} else {
		protected.Use(middleware.DevUserFallback())
	}

	// Conversations
	convSvc := service.NewConversationService(convRepo)
	conv := handler.NewConversationHandler(convSvc)
	conversations := protected.Group("/conversations")
	{
		conversations.GET("", conv.List)
		conversations.POST("", conv.Create)
		conversations.GET("/:id/messages", conv.ListMessages)
		conversations.POST("/:id/messages", conv.AddMessage)
	}

	// Memories
	memSvc := service.NewMemoryService(memRepo)
	mem := handler.NewMemoryHandler(memSvc)
	memories := protected.Group("/memories")
	{
		memories.GET("", mem.List)
		memories.GET("/search", mem.Search)
		memories.POST("", mem.Create)
		memories.PATCH("/:id", mem.Update)
		memories.DELETE("/:id", mem.Delete)
	}

	// AI chat
	chatSvc := service.NewChatService(convRepo, memRepo, gemini, historyLimit)
	if integrationSvc != nil {
		chatSvc.SetIntegrationService(integrationSvc)
	}
	chatHandler := handler.NewChatAIHandler(chatSvc)
	protected.POST("/chat", chatHandler.Chat)

	// Integrations
	if integrationSvc != nil {
		intHandler := handler.NewIntegrationHandler(integrationSvc)
		intGroup := protected.Group("/integrations")
		{
			intGroup.GET("/status", intHandler.Status)
			intGroup.POST("/google/connect", intHandler.BeginGoogleConnect)
			intGroup.POST("/:provider/disconnect", intHandler.Disconnect)
			intGroup.POST("/weather/city", intHandler.SetWeatherCity)
		}
		// OAuth callback is NOT behind auth middleware — the browser follows this redirect.
		v1.GET("/integrations/google/callback", intHandler.GoogleCallback)
	}
}
