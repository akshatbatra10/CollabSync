package config

import (
	"encoding/base64"
	"testing"
	"time"
)

func TestLoad(t *testing.T) {
	t.Setenv("JWT_SECRET", base64.StdEncoding.EncodeToString([]byte("an-unguessable-test-secret-that-is-32b+")))
	t.Setenv("KAFKA_BROKERS", "k1:9092, k2:9092")
	t.Setenv("ALLOWED_ORIGINS", "http://a.test,http://b.test")
	t.Setenv("ACCESS_CACHE_TTL", "45s")

	cfg, err := Load()
	if err != nil {
		t.Fatal(err)
	}
	if len(cfg.KafkaBrokers) != 2 || cfg.KafkaBrokers[1] != "k2:9092" {
		t.Fatalf("brokers = %v", cfg.KafkaBrokers)
	}
	if cfg.AccessCacheTTL != 45*time.Second || len(cfg.AllowedOrigins) != 2 {
		t.Fatalf("unexpected config %+v", cfg)
	}
}

func TestLoadRejectsMissingOrWeakSecret(t *testing.T) {
	t.Setenv("JWT_SECRET", "")
	if _, err := Load(); err == nil {
		t.Fatal("missing secret should fail")
	}
	t.Setenv("JWT_SECRET", base64.StdEncoding.EncodeToString([]byte("short")))
	if _, err := Load(); err == nil {
		t.Fatal("short secret should fail")
	}
	t.Setenv("JWT_SECRET", "%%%not-base64")
	if _, err := Load(); err == nil {
		t.Fatal("non-base64 secret should fail")
	}
}
