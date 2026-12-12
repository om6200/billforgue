CREATE TABLE usage_events (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES tenants (id),
    subscription_id BIGINT NOT NULL REFERENCES subscriptions (id),
    metric VARCHAR(50) NOT NULL,
    quantity BIGINT NOT NULL CHECK (quantity > 0),
    event_time TIMESTAMPTZ NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_usage_events_tenant_idempotency_key
        UNIQUE (tenant_id, idempotency_key)
);

CREATE INDEX idx_usage_events_tenant_subscription_event_time
    ON usage_events (tenant_id, subscription_id, event_time);
