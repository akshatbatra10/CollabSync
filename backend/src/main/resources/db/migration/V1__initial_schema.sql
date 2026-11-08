CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    email         VARCHAR(255) NOT NULL UNIQUE,
    full_name     VARCHAR(120) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ
);

CREATE TABLE projects (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description TEXT,
    owner_id    BIGINT       NOT NULL REFERENCES users (id),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ
);

CREATE TABLE project_members (
    id         BIGSERIAL PRIMARY KEY,
    project_id BIGINT      NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role       VARCHAR(20) NOT NULL,
    joined_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_project_member UNIQUE (project_id, user_id)
);
CREATE INDEX idx_project_members_user ON project_members (user_id);

CREATE TABLE tasks (
    id            BIGSERIAL PRIMARY KEY,
    project_id    BIGINT           NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    title         VARCHAR(200)     NOT NULL,
    description   TEXT,
    status        VARCHAR(20)      NOT NULL,
    priority      VARCHAR(10)      NOT NULL,
    assignee_id   BIGINT           REFERENCES users (id) ON DELETE SET NULL,
    created_by_id BIGINT           NOT NULL REFERENCES users (id),
    due_date      DATE,
    -- Fractional ordering inside a board column: a move rewrites one row, not the column.
    position      DOUBLE PRECISION NOT NULL,
    version       BIGINT           NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ      NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ
);
CREATE INDEX idx_tasks_board ON tasks (project_id, status, position);
CREATE INDEX idx_tasks_assignee ON tasks (assignee_id);

CREATE TABLE comments (
    id         BIGSERIAL PRIMARY KEY,
    task_id    BIGINT      NOT NULL REFERENCES tasks (id) ON DELETE CASCADE,
    author_id  BIGINT      NOT NULL REFERENCES users (id),
    content    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ
);
CREATE INDEX idx_comments_task ON comments (task_id, created_at);

CREATE TABLE notifications (
    id             BIGSERIAL PRIMARY KEY,
    recipient_id   BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_id       UUID        NOT NULL,
    type           VARCHAR(40) NOT NULL,
    project_id     BIGINT,
    task_id        BIGINT,
    actor_username VARCHAR(50),
    message        TEXT        NOT NULL,
    read_at        TIMESTAMPTZ,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- Makes the Kafka consumer idempotent: a redelivered event cannot notify twice.
    CONSTRAINT uq_notification_event_recipient UNIQUE (event_id, recipient_id)
);
CREATE INDEX idx_notifications_recipient ON notifications (recipient_id, created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications (recipient_id) WHERE read_at IS NULL;

CREATE TABLE outbox_events (
    id             UUID PRIMARY KEY,
    aggregate_type VARCHAR(40) NOT NULL,
    aggregate_id   BIGINT      NOT NULL,
    event_type     VARCHAR(40) NOT NULL,
    partition_key  VARCHAR(64) NOT NULL,
    payload        TEXT        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at   TIMESTAMPTZ,
    attempts       INT         NOT NULL DEFAULT 0,
    last_error     TEXT
);
CREATE INDEX idx_outbox_unpublished ON outbox_events (created_at) WHERE published_at IS NULL;
