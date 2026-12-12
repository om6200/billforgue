 CREATE TABLE subscriptions (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES tenants (id),
    customer_id BIGINT NOT NULL REFERENCES customers (id),
    plan_id BIGINT NOT NULL REFERENCES plans (id),
    next_plan_id BIGINT REFERENCES plans (id),
    status VARCHAR(20) NOT NULL,
    trial_end TIMESTAMPTZ,
    current_period_start TIMESTAMPTZ NOT NULL,
    current_period_end TIMESTAMPTZ NOT NULL,
    cancel_at_period_end BOOLEAN NOT NULL DEFAULT FALSE,
    cancelled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_subscriptions_tenant_status
    ON subscriptions (tenant_id, status);

CREATE INDEX idx_subscriptions_tenant_customer
    ON subscriptions (tenant_id, customer_id);

CREATE UNIQUE INDEX uq_subscriptions_live
    ON subscriptions (tenant_id, customer_id, plan_id)
    WHERE status <> 'CANCELLED';
