// Command gateway pushes CollabSync events to browsers over WebSocket.
package main

import (
	"context"
	"errors"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"sync/atomic"
	"syscall"
	"time"

	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/access"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/auth"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/config"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/consumer"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/hub"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/server"
	"github.com/prometheus/client_golang/prometheus"
	"github.com/prometheus/client_golang/prometheus/collectors"
)

func main() {
	log := slog.New(slog.NewJSONHandler(os.Stdout, nil))
	if err := run(log); err != nil {
		log.Error("gateway stopped", "err", err)
		os.Exit(1)
	}
}

func run(log *slog.Logger) error {
	cfg, err := config.Load()
	if err != nil {
		return err
	}

	reg := prometheus.NewRegistry()
	reg.MustRegister(collectors.NewGoCollector(), collectors.NewProcessCollector(collectors.ProcessCollectorOpts{}))

	h := hub.New(hub.NewMetrics(reg), log)
	ready := &atomic.Bool{}
	srv := server.New(h, auth.NewVerifier(cfg.JWTSecret), access.NewHTTPChecker(cfg.CoreAPIURL, cfg.AccessCacheTTL),
		cfg.AllowedOrigins, ready, log)
	httpServer := &http.Server{
		Addr:              ":" + cfg.Port,
		Handler:           srv.Routes(reg),
		ReadHeaderTimeout: 5 * time.Second,
	}

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	cons := consumer.New(cfg.KafkaBrokers, cfg.KafkaTopic, cfg.KafkaGroupID, h, reg, log)
	consumerDone := make(chan error, 1)
	go func() { consumerDone <- cons.Run(ctx) }()

	serverErr := make(chan error, 1)
	go func() {
		log.Info("gateway listening", "port", cfg.Port, "topic", cfg.KafkaTopic, "group", cfg.KafkaGroupID)
		if err := httpServer.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			serverErr <- err
		}
	}()
	ready.Store(true)

	select {
	case err := <-serverErr:
		return err
	case <-ctx.Done():
	}

	// Graceful shutdown: stop accepting, let open requests finish, then stop consuming.
	log.Info("shutting down")
	ready.Store(false)
	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	if err := httpServer.Shutdown(shutdownCtx); err != nil {
		log.Warn("http shutdown", "err", err)
	}
	return <-consumerDone
}
