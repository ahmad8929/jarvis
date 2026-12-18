package config

import (
	"os"
	"strconv"
	"time"
)

type Config struct {
	Port               string
	Env                string
	DatabaseURL        string
	GeminiAPIKey       string
	GeminiModel        string
	GeminiTimeout      time.Duration
	GeminiHistoryLimit int

	// JWT authentication
	JWTSecret        string
	JWTAccessExpiry  time.Duration // default 1 hour
	JWTRefreshExpiry time.Duration // default 30 days

	// Google OAuth2 (required only when Gmail / Calendar integrations are used)
	GoogleClientID     string
	GoogleClientSecret string
	GoogleRedirectURL  string

	// Token encryption: base64-encoded 32-byte AES-256 key.
	// Generate with: openssl rand -base64 32
	TokenEncryptionKey string

	// OpenWeatherMap API key (free tier)
	WeatherAPIKey string
}

func Load() *Config {
	port := os.Getenv("PORT")
	if port == "" {
		port = "8080"
	}
	env := os.Getenv("APP_ENV")
	if env == "" {
		env = "development"
	}
	model := os.Getenv("GEMINI_MODEL")
	if model == "" {
		model = "gemini-3.5-flash-lite"
	}
	timeout := 30 * time.Second
	if v := os.Getenv("GEMINI_TIMEOUT"); v != "" {
		if s, err := strconv.Atoi(v); err == nil && s > 0 {
			timeout = time.Duration(s) * time.Second
		}
	}
	historyLimit := 20
	if v := os.Getenv("GEMINI_HISTORY_LIMIT"); v != "" {
		if n, err := strconv.Atoi(v); err == nil && n > 0 {
			historyLimit = n
		}
	}

	redirectURL := os.Getenv("GOOGLE_REDIRECT_URL")
	if redirectURL == "" {
		redirectURL = "http://localhost:8080/api/v1/integrations/google/callback"
	}

	jwtAccess := 1 * time.Hour
	if v := os.Getenv("JWT_ACCESS_EXPIRY_SECONDS"); v != "" {
		if s, err := strconv.Atoi(v); err == nil && s > 0 {
			jwtAccess = time.Duration(s) * time.Second
		}
	}
	jwtRefresh := 30 * 24 * time.Hour
	if v := os.Getenv("JWT_REFRESH_EXPIRY_DAYS"); v != "" {
		if d, err := strconv.Atoi(v); err == nil && d > 0 {
			jwtRefresh = time.Duration(d) * 24 * time.Hour
		}
	}

	return &Config{
		Port:               port,
		Env:                env,
		DatabaseURL:        os.Getenv("DATABASE_URL"),
		GeminiAPIKey:       os.Getenv("GEMINI_API_KEY"),
		GeminiModel:        model,
		GeminiTimeout:      timeout,
		GeminiHistoryLimit: historyLimit,
		JWTSecret:          os.Getenv("JWT_SECRET"),
		JWTAccessExpiry:    jwtAccess,
		JWTRefreshExpiry:   jwtRefresh,
		GoogleClientID:     os.Getenv("GOOGLE_CLIENT_ID"),
		GoogleClientSecret: os.Getenv("GOOGLE_CLIENT_SECRET"),
		GoogleRedirectURL:  redirectURL,
		TokenEncryptionKey: os.Getenv("TOKEN_ENCRYPTION_KEY"),
		WeatherAPIKey:      os.Getenv("WEATHER_API_KEY"),
	}
}
