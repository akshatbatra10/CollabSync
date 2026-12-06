// Package config loads gateway settings from environment variables.
package config

import (
	"encoding/base64"
	"errors"
	"fmt"
	"os"
	"strings"
	"time"
)

type Config struct {
	Port           string
	KafkaBrokers   []string
	KafkaTopic     string
	KafkaGroupID   string
	JWTSecret      []byte
	CoreAPIURL     string
	AllowedOrigins []string
	AccessCacheTTL time.Duration
}

// Load reads the environment. Every gateway instance must see every event (it only knows
// its own sockets), so the default consumer group is unique per host.
func Load() (Config, error) {
	host, _ := os.Hostname()
	cfg := Config{
		Port:           getenv("PORT", "8081"),
		KafkaBrokers:   splitList(getenv("KAFKA_BROKERS", "localhost:9092")),
		KafkaTopic:     getenv("KAFKA_TOPIC", "collabsync.events"),
		KafkaGroupID:   getenv("KAFKA_GROUP_ID", "realtime-gateway-"+host),
		CoreAPIURL:     strings.TrimRight(getenv("CORE_API_URL", "http://localhost:8080"), "/"),
		AllowedOrigins: splitList(getenv("ALLOWED_ORIGINS", "http://localhost:5173")),
	}

	ttl, err := time.ParseDuration(getenv("ACCESS_CACHE_TTL", "30s"))
	if err != nil {
		return Config{}, fmt.Errorf("ACCESS_CACHE_TTL: %w", err)
	}
	cfg.AccessCacheTTL = ttl

	secret := os.Getenv("JWT_SECRET")
	if secret == "" {
		return Config{}, errors.New("JWT_SECRET is required (base64, same value as the core API)")
	}
	cfg.JWTSecret, err = base64.StdEncoding.DecodeString(secret)
	if err != nil {
		return Config{}, fmt.Errorf("JWT_SECRET must be base64: %w", err)
	}
	if len(cfg.JWTSecret) < 32 {
		return Config{}, errors.New("JWT_SECRET must decode to at least 32 bytes")
	}
	return cfg, nil
}

func getenv(key, fallback string) string {
	if v := strings.TrimSpace(os.Getenv(key)); v != "" {
		return v
	}
	return fallback
}

func splitList(s string) []string {
	var out []string
	for _, part := range strings.Split(s, ",") {
		if p := strings.TrimSpace(part); p != "" {
			out = append(out, p)
		}
	}
	return out
}
