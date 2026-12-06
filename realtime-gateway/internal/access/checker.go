// Package access decides whether a user may watch a project's board. The core API owns
// membership, so the gateway asks it and caches the answer briefly.
package access

import (
	"context"
	"fmt"
	"net/http"
	"sync"
	"time"
)

type Checker interface {
	CanView(ctx context.Context, token string, userID, projectID int64) (bool, error)
}

type key struct{ user, project int64 }

type entry struct {
	allowed bool
	expires time.Time
}

// HTTPChecker calls GET /api/projects/{id} with the user's own token: 200 means member,
// 403/404 means not. Both answers are cached for the TTL; errors are not cached.
type HTTPChecker struct {
	baseURL string
	client  *http.Client
	ttl     time.Duration
	now     func() time.Time

	mu    sync.Mutex
	cache map[key]entry
}

func NewHTTPChecker(baseURL string, ttl time.Duration) *HTTPChecker {
	return &HTTPChecker{
		baseURL: baseURL,
		client:  &http.Client{Timeout: 3 * time.Second},
		ttl:     ttl,
		now:     time.Now,
		cache:   make(map[key]entry),
	}
}

func (c *HTTPChecker) CanView(ctx context.Context, token string, userID, projectID int64) (bool, error) {
	k := key{userID, projectID}
	c.mu.Lock()
	if e, ok := c.cache[k]; ok && c.now().Before(e.expires) {
		c.mu.Unlock()
		return e.allowed, nil
	}
	c.mu.Unlock()

	req, err := http.NewRequestWithContext(ctx, http.MethodGet,
		fmt.Sprintf("%s/api/projects/%d", c.baseURL, projectID), nil)
	if err != nil {
		return false, err
	}
	req.Header.Set("Authorization", "Bearer "+token)
	resp, err := c.client.Do(req)
	if err != nil {
		return false, fmt.Errorf("core api unreachable: %w", err)
	}
	defer resp.Body.Close()

	var allowed bool
	switch resp.StatusCode {
	case http.StatusOK:
		allowed = true
	case http.StatusForbidden, http.StatusNotFound, http.StatusUnauthorized:
		allowed = false
	default:
		return false, fmt.Errorf("core api returned %d", resp.StatusCode)
	}

	c.mu.Lock()
	c.cache[k] = entry{allowed: allowed, expires: c.now().Add(c.ttl)}
	c.mu.Unlock()
	return allowed, nil
}
