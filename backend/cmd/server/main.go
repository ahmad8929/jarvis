package main

import (
	"context"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"
	_ "time/tzdata"

	"github.com/ahmad/jarvis/backend/config"
	"github.com/ahmad/jarvis/backend/database"
	"github.com/ahmad/jarvis/backend/internal/ai"
	"github.com/ahmad/jarvis/backend/internal/auth"
	"github.com/ahmad/jarvis/backend/internal/integration"
	integrationOAuth "github.com/ahmad/jarvis/backend/internal/integration/oauth"
	"github.com/ahmad/jarvis/backend/internal/repository"
	"github.com/ahmad/jarvis/backend/middleware"
	"github.com/ahmad/jarvis/backend/routes"
	"github.com/gin-gonic/gin"
)

func main() {
	cfg := config.Load()

	if cfg.Env == "production" {
		gin.SetMode(gin.ReleaseMode)
		validateProductionConfig(cfg)
	}
	logStartupConfig(cfg)

	// Database — optional at startup; endpoints degrade gracefully when absent.
	var db *database.DB
	if cfg.DatabaseURL != "" {
		ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
		var err error
		db, err = database.Connect(ctx, cfg.DatabaseURL)
		cancel()
		if err != nil {
			log.Printf("WARNING: database unavailable: %v", err)
			log.Println("Starting without database. Most endpoints will not be registered.")
		}
	} else {
		log.Println("DATABASE_URL not set — starting without database.")
	}

	// Gemini client — optional.
	var gemini *ai.Client
	if cfg.GeminiAPIKey != "" {
		var err error
		gemini, err = ai.NewClient(cfg.GeminiAPIKey, cfg.GeminiModel, cfg.GeminiTimeout)
		if err != nil {
			log.Printf("WARNING: Gemini client init failed: %v", err)
		} else {
			log.Printf("Gemini configured: model=%s timeout=%s", cfg.GeminiModel, cfg.GeminiTimeout)
		}
	} else {
		log.Println("GEMINI_API_KEY not set — AI chat endpoint will return 503.")
	}

	// Auth service — requires DB + JWT_SECRET.
	var authSvc *auth.Service
	if db != nil {
		if cfg.JWTSecret == "" {
			log.Println("WARNING: JWT_SECRET not set — API routes will be accessible without authentication. Set JWT_SECRET before production deployment.")
		} else {
			userRepo := repository.NewUserRepository(db)
			authSvc = auth.NewService(userRepo, cfg.JWTSecret, cfg.JWTAccessExpiry, cfg.JWTRefreshExpiry)
			log.Printf("Auth configured: access_expiry=%s refresh_expiry=%s",
				cfg.JWTAccessExpiry, cfg.JWTRefreshExpiry)
		}
	}

	// Integration service — optional. Requires DB + encryption key.
	var integrationSvc *integration.Service
	if db != nil && cfg.TokenEncryptionKey != "" && cfg.GoogleClientID != "" {
		google := integrationOAuth.NewGoogleProvider(
			cfg.GoogleClientID, cfg.GoogleClientSecret, cfg.GoogleRedirectURL)
		repo := integration.NewRepository(db)
		var err error
		integrationSvc, err = integration.NewService(repo, google, cfg.WeatherAPIKey, cfg.TokenEncryptionKey)
		if err != nil {
			log.Printf("WARNING: integration service init failed: %v", err)
		} else {
			log.Println("Integration service configured.")
			if cfg.WeatherAPIKey == "" {
				log.Println("WEATHER_API_KEY not set — weather queries will fail.")
			}
		}
	} else {
		log.Println("Integration service not started (GOOGLE_CLIENT_ID or TOKEN_ENCRYPTION_KEY not set, or no database).")
	}

	router := gin.New()
	router.Use(gin.Recovery())
	router.Use(middleware.Logger())
	router.Use(middleware.CORS())

	routes.Register(router, db, gemini, cfg.GeminiHistoryLimit, integrationSvc, authSvc)

	srv := &http.Server{
		Addr:         ":" + cfg.Port,
		Handler:      router,
		ReadTimeout:  30 * time.Second,
		WriteTimeout: 60 * time.Second,
		IdleTimeout:  120 * time.Second,
	}

	go func() {
		log.Printf("JARVIS backend starting on port %s (env: %s)", cfg.Port, cfg.Env)
		if err := srv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			log.Fatalf("server error: %v", err)
		}
	}()

	quit := make(chan os.Signal, 1)
	signal.Notify(quit, syscall.SIGINT, syscall.SIGTERM)
	<-quit

	log.Println("shutting down server...")
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()

	if err := srv.Shutdown(ctx); err != nil {
		log.Fatalf("forced shutdown: %v", err)
	}
	if db != nil {
		db.Close()
	}
	log.Println("server stopped")
}

// validateProductionConfig hard-fails if required production settings are missing.
func validateProductionConfig(cfg *config.Config) {
	var missing []string
	if cfg.JWTSecret == "" {
		missing = append(missing, "JWT_SECRET")
	}
	if cfg.DatabaseURL == "" {
		missing = append(missing, "DATABASE_URL")
	}
	if cfg.GeminiAPIKey == "" {
		missing = append(missing, "GEMINI_API_KEY")
	}
	if cfg.TokenEncryptionKey == "" {
		missing = append(missing, "TOKEN_ENCRYPTION_KEY")
	}
	if len(missing) > 0 {
		log.Fatalf("FATAL: missing required production environment variables: %v", missing)
	}
}

// logStartupConfig prints which optional services are active (no secret values).
func logStartupConfig(cfg *config.Config) {
	log.Printf("env=%s port=%s", cfg.Env, cfg.Port)
	log.Printf("database=%v gemini=%v jwt=%v integrations=%v",
		cfg.DatabaseURL != "",
		cfg.GeminiAPIKey != "",
		cfg.JWTSecret != "",
		cfg.TokenEncryptionKey != "" && cfg.GoogleClientID != "",
	)
}
