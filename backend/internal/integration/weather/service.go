// Package weather provides current and forecast weather via OpenWeatherMap API.
// Free tier: 1 000 calls/day, 60/min.
// Docs: https://openweathermap.org/current and https://openweathermap.org/forecast5
package weather

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"time"
)

const (
	currentURL  = "https://api.openweathermap.org/data/2.5/weather"
	forecastURL = "https://api.openweathermap.org/data/2.5/forecast"
)

// WeatherResult is the structured result for current weather queries.
type WeatherResult struct {
	City        string
	Country     string
	Description string
	TempC       float64
	FeelsLikeC  float64
	Humidity    int
	WindKph     float64
}

// ForecastEntry is one 3-hour slot from OpenWeatherMap.
type ForecastEntry struct {
	TimeUTC     time.Time
	Description string
	TempC       float64
	RainMM      float64
}

// Service wraps OpenWeatherMap calls.
type Service struct {
	apiKey     string
	httpClient *http.Client
}

func NewService(apiKey string) *Service {
	return &Service{apiKey: apiKey, httpClient: &http.Client{Timeout: 10 * time.Second}}
}

// GetCurrent returns the current weather for a city name (e.g. "London").
func (s *Service) GetCurrent(ctx context.Context, city string) (*WeatherResult, error) {
	params := url.Values{
		"q": {city}, "appid": {s.apiKey}, "units": {"metric"},
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, currentURL+"?"+params.Encode(), nil)
	if err != nil {
		return nil, err
	}
	resp, err := s.httpClient.Do(req)
	if err != nil {
		return nil, fmt.Errorf("weather http: %w", err)
	}
	defer resp.Body.Close()
	body, _ := io.ReadAll(io.LimitReader(resp.Body, 64*1024))
	if resp.StatusCode == http.StatusUnauthorized || resp.StatusCode == http.StatusForbidden {
		return nil, fmt.Errorf("weather_api_key_invalid")
	}
	if resp.StatusCode == http.StatusNotFound {
		return nil, fmt.Errorf("city_not_found: %s", city)
	}
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("weather api %d", resp.StatusCode)
	}
	var owm owmCurrentResponse
	if err := json.Unmarshal(body, &owm); err != nil {
		return nil, fmt.Errorf("parse weather: %w", err)
	}
	desc := ""
	if len(owm.Weather) > 0 {
		desc = owm.Weather[0].Description
	}
	return &WeatherResult{
		City: owm.Name, Country: owm.Sys.Country, Description: desc,
		TempC: owm.Main.Temp, FeelsLikeC: owm.Main.FeelsLike,
		Humidity: owm.Main.Humidity, WindKph: owm.Wind.Speed * 3.6,
	}, nil
}

// GetForecast returns the 5-day / 3-hour forecast (up to limit slots).
func (s *Service) GetForecast(ctx context.Context, city string, limit int) ([]ForecastEntry, error) {
	params := url.Values{
		"q": {city}, "appid": {s.apiKey}, "units": {"metric"},
		"cnt": {fmt.Sprintf("%d", limit)},
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, forecastURL+"?"+params.Encode(), nil)
	if err != nil {
		return nil, err
	}
	resp, err := s.httpClient.Do(req)
	if err != nil {
		return nil, fmt.Errorf("weather forecast http: %w", err)
	}
	defer resp.Body.Close()
	body, _ := io.ReadAll(io.LimitReader(resp.Body, 128*1024))
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("weather forecast api %d", resp.StatusCode)
	}
	var owm owmForecastResponse
	if err := json.Unmarshal(body, &owm); err != nil {
		return nil, fmt.Errorf("parse forecast: %w", err)
	}
	entries := make([]ForecastEntry, 0, len(owm.List))
	for _, item := range owm.List {
		desc := ""
		if len(item.Weather) > 0 {
			desc = item.Weather[0].Description
		}
		entries = append(entries, ForecastEntry{
			TimeUTC:     time.Unix(item.Dt, 0).UTC(),
			Description: desc,
			TempC:       item.Main.Temp,
			RainMM:      item.Rain.ThreeH,
		})
	}
	return entries, nil
}

// ── OpenWeatherMap response types ─────────────────────────────────────────────

type owmCurrentResponse struct {
	Name    string `json:"name"`
	Weather []struct {
		Description string `json:"description"`
	} `json:"weather"`
	Main struct {
		Temp      float64 `json:"temp"`
		FeelsLike float64 `json:"feels_like"`
		Humidity  int     `json:"humidity"`
	} `json:"main"`
	Wind struct {
		Speed float64 `json:"speed"`
	} `json:"wind"`
	Sys struct {
		Country string `json:"country"`
	} `json:"sys"`
}

type owmForecastResponse struct {
	List []struct {
		Dt   int64 `json:"dt"`
		Main struct {
			Temp float64 `json:"temp"`
		} `json:"main"`
		Weather []struct {
			Description string `json:"description"`
		} `json:"weather"`
		Rain struct {
			ThreeH float64 `json:"3h"`
		} `json:"rain"`
	} `json:"list"`
}
