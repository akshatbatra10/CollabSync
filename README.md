# CollabSync

Real-time project and task collaboration: shared Kanban boards, roles, comments with
@mentions, and live notifications. Built as two services: a **Java / Spring Boot core API**
and a **Go realtime gateway**, connected through **Kafka** using the transactional outbox pattern.

![Board](docs/screenshots/board.png)

| Task details and comments | Live notifications |
| --- | --- |
| ![Task drawer](docs/screenshots/task-drawer.png) | ![Notifications](docs/screenshots/notifications.png) |

## Features

- **Projects and roles.** Owner, admin, contributor and viewer roles, enforced on every endpoint. Non-members get `404`, so project IDs cannot be probed.
- **Kanban board.** Drag-and-drop across *To do / In progress / In review / Done*, with filters by text, assignee and priority.
- **Live collaboration.** When a teammate moves, creates or edits a card, it updates on everyone's board without a refresh.
- **Comments and @mentions.** Mentioning a project member notifies them. Mentions of non-members are ignored.
- **Notification inbox.** Assignments, mentions, comments and membership changes, with unread counts and mark-as-read.
- **Safe concurrent edits.** Optimistic locking: if two people edit the same card, the second save gets `409 Conflict` instead of silently overwriting the first.

## Architecture

```mermaid
flowchart LR
    B[Browser<br/>React + TanStack Query] -- REST /api --> N[nginx]
    B -- WebSocket /ws --> N
    N --> A[Core API<br/>Java 21 · Spring Boot 3]
    N --> G[Realtime gateway<br/>Go]
    A -- same transaction --> P[(PostgreSQL<br/>data + outbox table)]
    A -- outbox relay --> K{{Kafka<br/>collabsync.events}}
    K -- group: core-api-notifications --> A
    K -- group: one per gateway instance --> G
    G -- membership check, cached --> A
```

**How one change flows.** Alice drags a card to *Done*:

1. The core API updates the task **and** inserts an event row into `outbox_events` in the **same database transaction**.
2. After the commit, the outbox relay publishes the row to Kafka. The key is the project ID, so events for one project stay in order.
3. Two independent consumer groups read it:
   - The **core API's notification consumer** writes inbox rows. The insert is idempotent (`ON CONFLICT DO NOTHING` on `event_id, recipient_id`), so redelivery never creates duplicates.
   - The **Go gateway** pushes the event to every browser viewing that board, and a notification frame to each recipient.
4. Other browsers refetch the board, and the recipient's bell updates.

### Design decisions

| Decision | Why |
| --- | --- |
| **Transactional outbox** instead of sending to Kafka from the request | No lost events if Kafka is down, and no events for changes that rolled back. Kafka can be unavailable without failing user requests. |
| **Relay woken after commit**, with polling as a fallback | Polling alone added up to the full poll interval to every update. Waking the relay from `@TransactionalEventListener(AFTER_COMMIT)` cut write-to-browser latency from **523 ms to 15–20 ms (p50)**. The poll still recovers rows left by a crash. |
| **`FOR UPDATE SKIP LOCKED`** to claim outbox rows | Several API instances can run the relay without double-publishing or blocking each other. |
| **Idempotent consumers** with retries (exponential backoff) and a **dead-letter topic** | Kafka delivers at least once. Duplicates become no-ops, and a poison message is parked instead of blocking its partition. |
| **Fractional positions** for card order | A move updates one row (the midpoint between its neighbours) instead of renumbering the column. The column is renumbered only when floating-point precision runs out. |
| **Separate Go gateway** for WebSockets | Long-lived connections scale differently from request/response traffic. Each gateway instance uses its own consumer group so it sees every event, and it holds no state except open sockets. |
| **Gateway asks the core API** whether a user may watch a project | Membership has one owner. Answers are cached for 30 s, and a `MEMBER_REMOVED` event evicts the user from the board room immediately. |
| **Server computes card positions** | Clients send "column + index". Two people dropping cards at the same moment cannot corrupt the ordering. |

**Known trade-off.** The gateway and the notification consumer read the same event independently, so a push can reach the browser a few milliseconds before the inbox row is committed. The UI shows the push immediately and re-syncs the inbox a second later.

## Tech stack

| Area | Technology |
| --- | --- |
| Core API | Java 21, Spring Boot 3.4, Spring Security (JWT), Spring Data JPA / Hibernate, Flyway, Spring Kafka |
| Realtime gateway | Go 1.23, gorilla/websocket, segmentio/kafka-go, golang-jwt, Prometheus client |
| Data | PostgreSQL 17, Apache Kafka 3.8 (KRaft, no ZooKeeper) |
| Frontend | React 18, TypeScript, Vite, Tailwind CSS, TanStack Query, @hello-pangea/dnd |
| Quality | JUnit 5, Mockito, Testcontainers, Awaitility, JaCoCo, Go `testing` with `-race`, Vitest, Testing Library |
| Operations | Docker (multi-stage, non-root images), Docker Compose, GitHub Actions, Actuator health probes, Prometheus, Grafana, OpenAPI / Swagger UI |

## Running locally

Requirements: Docker Desktop.

```bash
cp .env.example .env
echo "JWT_SECRET=$(openssl rand -base64 32)" >> .env
docker compose up --build
```

| URL | What |
| --- | --- |
| http://localhost:3000 | App (sign up two users in two browsers to see live updates) |
| http://localhost:8080/swagger-ui.html | Interactive API docs |
| http://localhost:8080/actuator/health | Core API health |
| http://localhost:8081/metrics | Gateway metrics |

Monitoring is optional: `docker compose --profile monitoring up` adds Prometheus (`:9090`) and Grafana (`:3001`).

**Developing one service at a time.** Start the infrastructure with `docker compose up postgres kafka`, then:

```bash
cd backend && cp .env.example .env   # set JWT_SECRET
./mvnw spring-boot:run               # :8080

cd realtime-gateway
JWT_SECRET=<same value> go run ./cmd/gateway   # :8081

cd frontend && npm install && npm run dev      # :5173, proxies /api and /ws
```

## API overview

All endpoints except `/api/auth/**` require `Authorization: Bearer <token>`. Errors use
[RFC 7807](https://www.rfc-editor.org/rfc/rfc7807) `application/problem+json`. The full contract is in Swagger UI.

| Method | Path | Notes |
| --- | --- | --- |
| `POST` | `/api/auth/signup`, `/api/auth/login` | Returns a JWT and the user |
| `GET` | `/api/projects` | My projects, with member and open-task counts |
| `POST/PUT/DELETE` | `/api/projects/{id}` | Update needs admin; delete needs owner |
| `GET/POST/PATCH/DELETE` | `/api/projects/{id}/members[/{userId}]` | Add, change role, remove, leave |
| `GET/POST` | `/api/projects/{id}/tasks` | Filters: `status`, `priority`, `assigneeId`, `q`; paginated |
| `PATCH` | `/api/tasks/{id}` | Partial update; requires `version` |
| `PUT` | `/api/tasks/{id}/assignee` | Assign or unassign; requires `version` |
| `POST` | `/api/tasks/{id}/move` | `{status, index, version}` for drag-and-drop |
| `GET/POST` | `/api/tasks/{id}/comments` | Parses @mentions |
| `GET` | `/api/notifications`, `/api/notifications/unread-count` | Inbox |
| `POST` | `/api/notifications/{id}/read`, `/api/notifications/read-all` | |

WebSocket (gateway): `GET /ws?token=<jwt>`, then send `{"action":"subscribe","projectId":12}`.

## Testing

```bash
cd backend && ./mvnw verify          # unit + Testcontainers integration tests, JaCoCo report
cd realtime-gateway && make test     # go test -race -cover ./...
cd frontend && npm test              # Vitest + Testing Library
```

- **Core API (35 tests).** The integration tests start real PostgreSQL and Kafka containers and cover:
  - the full REST → outbox → Kafka → inbox flow
  - authorization rules (401, 403 and 404 cases)
  - drag-and-drop ordering
  - `409` on stale edits
  - idempotent redelivery
  - relay wake-up after commit

  Unit tests cover ordering maths, mention parsing, JWT rules and service logic.
- **Gateway.** JWT validation (expiry, algorithm, issuer), routing, slow-client eviction, membership-cache expiry and the WebSocket handshake, all run under the race detector.
- **Frontend.** Board reordering, error mapping, formatting, the task card and the sign-in form.

CI (GitHub Actions) runs all three suites and builds every Docker image on each push.

### Measured performance

Local Docker Compose on an Apple-silicon MacBook, 100 sequential task creations, a WebSocket client subscribed to the board:

| Metric | p50 | p95 |
| --- | --- | --- |
| `POST /tasks` response time | 13–18 ms | 30–39 ms |
| Write → event received in browser (relay polling only) | 523 ms | 557 ms |
| Write → event received in browser (relay woken after commit) | **15–20 ms** | **34–44 ms** |

## Project structure

```
backend/             Spring Boot core API
  controller/        REST endpoints (thin: validation + delegation)
  service/           Business rules, authorization, board ordering
  events/            Domain event, outbox writer/relay, notification consumer
  repository/        Spring Data repositories, specifications, projections
  domain/            JPA entities and enums
  resources/db/migration/   Flyway SQL migrations
realtime-gateway/    Go WebSocket service (cmd/ + internal/{auth,hub,access,consumer,server})
frontend/            React SPA (api/, context/, hooks/, components/, pages/)
ops/                 Prometheus config
docker-compose.yml   Full local environment
```

## Roadmap

- Refresh tokens and token revocation
- Rate limiting on authentication endpoints
- Per-project event ordering across multiple relay instances (partitioned relay)
- File attachments on tasks (S3-compatible storage)
- Kubernetes manifests with horizontal autoscaling for the gateway
