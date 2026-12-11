// Package oauth implements Google OAuth 2.0 authorization code flow.
// The client secret lives only on the backend and is never sent to Android.
// PKCE (S256) is used for the authorization request; the verifier is stored
// transiently in the oauth_state row and cleared after the callback.
package oauth

import (
	"context"
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strings"
	"time"
)

const (
	googleAuthEndpoint  = "https://accounts.google.com/o/oauth2/v2/auth"
	googleTokenEndpoint = "https://oauth2.googleapis.com/token"
	googleRevokeEndpoint = "https://oauth2.googleapis.com/revoke"
)

// ScopeGmail is the read-only Gmail scope.
const ScopeGmail = "https://www.googleapis.com/auth/gmail.readonly"

// ScopeCalendar is the read-only Calendar scope.
const ScopeCalendar = "https://www.googleapis.com/auth/calendar.readonly"

// GoogleProvider holds the Google OAuth2 application credentials.
type GoogleProvider struct {
	ClientID     string
	ClientSecret string
	RedirectURL  string
	HTTPClient   *http.Client
}

func NewGoogleProvider(clientID, clientSecret, redirectURL string) *GoogleProvider {
	return &GoogleProvider{
		ClientID:     clientID,
		ClientSecret: clientSecret,
		RedirectURL:  redirectURL,
		HTTPClient:   &http.Client{Timeout: 15 * time.Second},
	}
}

// AuthResult holds everything needed after a successful token exchange.
type AuthResult struct {
	AccessToken  string
	RefreshToken string // may be empty on subsequent refreshes
	ExpiresAt    time.Time
	Scopes       string
}

// StatePayload is what we pack into the oauth_state column before redirecting.
// The state parameter itself is a random UUID; the verifier is kept here.
type StatePayload struct {
	UserID   string `json:"user_id"`
	Provider string `json:"provider"`
	Verifier string `json:"verifier"` // PKCE code_verifier
}

// BuildAuthURL creates the Google authorization URL and returns both the URL
// and the PKCE verifier (store the verifier in the state row in the DB).
func (p *GoogleProvider) BuildAuthURL(state string, scopes []string) (authURL, verifier string, err error) {
	verifier, err = randomBase64URL(32)
	if err != nil {
		return "", "", fmt.Errorf("pkce verifier: %w", err)
	}

	challenge := pkceChallenge(verifier)

	params := url.Values{
		"client_id":             {p.ClientID},
		"redirect_uri":          {p.RedirectURL},
		"response_type":         {"code"},
		"scope":                 {strings.Join(scopes, " ")},
		"state":                 {state},
		"access_type":           {"offline"},
		"prompt":                {"consent"},
		"code_challenge":        {challenge},
		"code_challenge_method": {"S256"},
	}

	return googleAuthEndpoint + "?" + params.Encode(), verifier, nil
}

// ExchangeCode exchanges an authorization code for access + refresh tokens.
func (p *GoogleProvider) ExchangeCode(ctx context.Context, code, verifier string) (*AuthResult, error) {
	values := url.Values{
		"client_id":     {p.ClientID},
		"client_secret": {p.ClientSecret},
		"code":          {code},
		"grant_type":    {"authorization_code"},
		"redirect_uri":  {p.RedirectURL},
		"code_verifier": {verifier},
	}

	return p.postToken(ctx, values)
}

// RefreshAccessToken uses a refresh token to obtain a new access token.
func (p *GoogleProvider) RefreshAccessToken(ctx context.Context, refreshToken string) (*AuthResult, error) {
	values := url.Values{
		"client_id":     {p.ClientID},
		"client_secret": {p.ClientSecret},
		"grant_type":    {"refresh_token"},
		"refresh_token": {refreshToken},
	}

	return p.postToken(ctx, values)
}

// RevokeToken revokes an access or refresh token.
func (p *GoogleProvider) RevokeToken(ctx context.Context, token string) error {
	resp, err := p.HTTPClient.PostForm(googleRevokeEndpoint, url.Values{"token": {token}})
	if err != nil {
		return fmt.Errorf("revoke request: %w", err)
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK && resp.StatusCode != http.StatusBadRequest {
		return fmt.Errorf("revoke returned %d", resp.StatusCode)
	}
	return nil
}

// ── private helpers ───────────────────────────────────────────────────────────

type tokenResponse struct {
	AccessToken  string `json:"access_token"`
	RefreshToken string `json:"refresh_token"`
	ExpiresIn    int    `json:"expires_in"`
	Scope        string `json:"scope"`
	TokenType    string `json:"token_type"`
	Error        string `json:"error"`
	ErrorDesc    string `json:"error_description"`
}

func (p *GoogleProvider) postToken(ctx context.Context, values url.Values) (*AuthResult, error) {
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, googleTokenEndpoint,
		strings.NewReader(values.Encode()))
	if err != nil {
		return nil, err
	}
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")

	resp, err := p.HTTPClient.Do(req)
	if err != nil {
		return nil, fmt.Errorf("token request: %w", err)
	}
	defer resp.Body.Close()

	body, _ := io.ReadAll(io.LimitReader(resp.Body, 16*1024))

	var tr tokenResponse
	if err := json.Unmarshal(body, &tr); err != nil {
		return nil, fmt.Errorf("parse token response: %w", err)
	}
	if tr.Error != "" {
		return nil, fmt.Errorf("google oauth error %s: %s", tr.Error, tr.ErrorDesc)
	}
	if tr.AccessToken == "" {
		return nil, fmt.Errorf("empty access_token in response")
	}

	return &AuthResult{
		AccessToken:  tr.AccessToken,
		RefreshToken: tr.RefreshToken,
		ExpiresAt:    time.Now().Add(time.Duration(tr.ExpiresIn) * time.Second),
		Scopes:       tr.Scope,
	}, nil
}

func randomBase64URL(n int) (string, error) {
	b := make([]byte, n)
	if _, err := rand.Read(b); err != nil {
		return "", err
	}
	return base64.RawURLEncoding.EncodeToString(b), nil
}

func pkceChallenge(verifier string) string {
	h := sha256.Sum256([]byte(verifier))
	return base64.RawURLEncoding.EncodeToString(h[:])
}

// RandomState generates a cryptographically random state string for CSRF.
func RandomState() (string, error) {
	return randomBase64URL(24)
}
