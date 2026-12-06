.PHONY: build test lint run

build:
	go build -o bin/gateway ./cmd/gateway

test:
	go test -race -cover ./...

lint:
	go vet ./...
	test -z "$$(gofmt -l .)"

run:
	go run ./cmd/gateway
