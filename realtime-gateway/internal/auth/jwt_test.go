package auth

import (
	"testing"
	"time"

	"github.com/golang-jwt/jwt/v5"
)

var secret = []byte("an-unguessable-test-secret-that-is-32b+")

func sign(t *testing.T, key []byte, method jwt.SigningMethod, c jwt.MapClaims) string {
	t.Helper()
	s, err := jwt.NewWithClaims(method, c).SignedString(key)
	if err != nil {
		t.Fatal(err)
	}
	return s
}

func validClaims(now time.Time) jwt.MapClaims {
	return jwt.MapClaims{"iss": "collabsync", "sub": "42", "username": "alice",
		"iat": now.Unix(), "exp": now.Add(time.Hour).Unix()}
}

func TestVerify(t *testing.T) {
	now := time.Date(2026, 1, 1, 10, 0, 0, 0, time.UTC)
	v := NewVerifier(secret)
	v.now = func() time.Time { return now }

	expired := validClaims(now)
	expired["exp"] = now.Add(-time.Minute).Unix()
	wrongIssuer := validClaims(now)
	wrongIssuer["iss"] = "someone-else"
	badSubject := validClaims(now)
	badSubject["sub"] = "not-a-number"

	tests := []struct {
		name    string
		token   string
		wantErr bool
	}{
		{"valid", sign(t, secret, jwt.SigningMethodHS256, validClaims(now)), false},
		{"expired", sign(t, secret, jwt.SigningMethodHS256, expired), true},
		{"wrong key", sign(t, []byte("a-completely-different-secret-key-32b"), jwt.SigningMethodHS256, validClaims(now)), true},
		{"wrong algorithm", sign(t, secret, jwt.SigningMethodHS512, validClaims(now)), true},
		{"wrong issuer", sign(t, secret, jwt.SigningMethodHS256, wrongIssuer), true},
		{"non-numeric subject", sign(t, secret, jwt.SigningMethodHS256, badSubject), true},
		{"garbage", "not-a-jwt", true},
	}
	for _, tc := range tests {
		t.Run(tc.name, func(t *testing.T) {
			p, err := v.Verify(tc.token)
			if tc.wantErr {
				if err == nil {
					t.Fatalf("expected error, got principal %+v", p)
				}
				return
			}
			if err != nil {
				t.Fatalf("unexpected error: %v", err)
			}
			if p.UserID != 42 || p.Username != "alice" {
				t.Fatalf("unexpected principal %+v", p)
			}
		})
	}
}
