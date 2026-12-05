CREATE TABLE plans (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES tenants (id),
    name VARCHAR(100) NOT NULL,
    code VARCHAR(50) NOT NULL,
    billing_interval VARCHAR(10) NOT NULL,
    base_price NUMERIC(12, 2) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'INR',
    included_units BIGINT NOT NULL DEFAULT 0,
    overage_price_per_unit NUMERIC(12, 4) NOT NULL DEFAULT 0,
    trial_days INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_plans_tenant_code UNIQUE (tenant_id, code)
);

CREATE INDEX idx_plans_tenant_id ON plans (tenant_id);
