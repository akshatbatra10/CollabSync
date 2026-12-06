package access

import (
	"context"
	"net/http"
	"net/http/httptest"
	"sync/atomic"
	"testing"
	"time"
)

func TestCanViewDelegatesToCoreAPIAndCaches(t *testing.T) {
	var calls atomic.Int32
	api := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		calls.Add(1)
		if r.Header.Get("Authorization") != "Bearer tok" {
			w.WriteHeader(http.StatusUnauthorized)
			return
		}
		switch r.URL.Path {
		case "/api/projects/1":
			w.WriteHeader(http.StatusOK)
		case "/api/projects/2":
			w.WriteHeader(http.StatusNotFound)
		default:
			w.WriteHeader(http.StatusInternalServerError)
		}
	}))
	defer api.Close()

	now := time.Unix(0, 0)
	c := NewHTTPChecker(api.URL, time.Minute)
	c.now = func() time.Time { return now }
	ctx := context.Background()

	if ok, err := c.CanView(ctx, "tok", 7, 1); err != nil || !ok {
		t.Fatalf("member: ok=%v err=%v", ok, err)
	}
	if ok, err := c.CanView(ctx, "tok", 7, 2); err != nil || ok {
		t.Fatalf("non-member: ok=%v err=%v", ok, err)
	}
	if _, err := c.CanView(ctx, "tok", 7, 3); err == nil {
		t.Fatal("server error should surface as an error")
	}

	c.CanView(ctx, "tok", 7, 1)
	c.CanView(ctx, "tok", 7, 2)
	if got := calls.Load(); got != 3 {
		t.Fatalf("cached answers should not call the API again: calls=%d", got)
	}

	now = now.Add(2 * time.Minute)
	c.CanView(ctx, "tok", 7, 1)
	if got := calls.Load(); got != 4 {
		t.Fatalf("expired entry should be refreshed: calls=%d", got)
	}
}
