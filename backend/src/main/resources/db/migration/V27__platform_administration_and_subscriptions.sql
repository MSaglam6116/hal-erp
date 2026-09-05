CREATE TABLE platform_users (
    id UUID PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    email VARCHAR(150),
    password_hash VARCHAR(255) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    role VARCHAR(30) NOT NULL DEFAULT 'SUPER_ADMIN',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    security_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_platform_users_username UNIQUE (username),
    CONSTRAINT ck_platform_users_role CHECK (role = 'SUPER_ADMIN'),
    CONSTRAINT ck_platform_users_security_version CHECK (security_version >= 0)
);

CREATE INDEX idx_platform_users_active ON platform_users (active, username);

CREATE TABLE organization_subscriptions (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL,
    plan_code VARCHAR(50) NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ,
    last_extended_at TIMESTAMPTZ,
    last_extended_by UUID,
    suspended_at TIMESTAMPTZ,
    suspended_by UUID,
    cancelled_at TIMESTAMPTZ,
    cancelled_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_organization_subscriptions_organization FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_organization_subscriptions_last_extended_by FOREIGN KEY (last_extended_by) REFERENCES platform_users (id),
    CONSTRAINT fk_organization_subscriptions_suspended_by FOREIGN KEY (suspended_by) REFERENCES platform_users (id),
    CONSTRAINT fk_organization_subscriptions_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES platform_users (id),
    CONSTRAINT uk_organization_subscriptions_organization UNIQUE (organization_id),
    CONSTRAINT ck_organization_subscriptions_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'CANCELLED')),
    CONSTRAINT ck_organization_subscriptions_plan_code CHECK (
        length(btrim(plan_code)) BETWEEN 1 AND 50 AND plan_code = upper(btrim(plan_code))
    ),
    CONSTRAINT ck_organization_subscriptions_period CHECK (ends_at IS NULL OR ends_at > starts_at),
    CONSTRAINT ck_organization_subscriptions_lifecycle CHECK (
        (status = 'ACTIVE' AND suspended_at IS NULL AND suspended_by IS NULL AND cancelled_at IS NULL AND cancelled_by IS NULL)
        OR (status = 'SUSPENDED' AND suspended_at IS NOT NULL AND suspended_by IS NOT NULL AND cancelled_at IS NULL AND cancelled_by IS NULL)
        OR (status = 'CANCELLED' AND cancelled_at IS NOT NULL AND cancelled_by IS NOT NULL)
    ),
    CONSTRAINT ck_organization_subscriptions_event_times CHECK (
        (last_extended_at IS NULL OR last_extended_at >= starts_at)
        AND (suspended_at IS NULL OR suspended_at >= starts_at)
        AND (cancelled_at IS NULL OR cancelled_at >= starts_at)
    ),
    CONSTRAINT ck_organization_subscriptions_version CHECK (version >= 0)
);

INSERT INTO organization_subscriptions (
    id, organization_id, status, plan_code, starts_at, ends_at,
    created_at, updated_at, version
)
SELECT gen_random_uuid(), organization.id, 'ACTIVE', 'STANDARD', organization.created_at, NULL,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
FROM organizations organization;

CREATE INDEX idx_organization_subscriptions_expiration
    ON organization_subscriptions (ends_at, organization_id)
    WHERE status = 'ACTIVE' AND ends_at IS NOT NULL;

ALTER TABLE audit_events ADD COLUMN actor_platform_user_id UUID;
ALTER TABLE audit_events ADD CONSTRAINT fk_audit_events_platform_actor
    FOREIGN KEY (actor_platform_user_id) REFERENCES platform_users (id);
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_single_actor
    CHECK (num_nonnulls(actor_user_id, actor_platform_user_id) <= 1);
CREATE INDEX idx_audit_events_platform_actor
    ON audit_events (actor_platform_user_id, occurred_at DESC, id DESC)
    WHERE actor_platform_user_id IS NOT NULL;

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT','STOCK_ADJUSTMENT','STOCK_TRANSFER',
    'CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION','COMMERCIAL_RULE','USER','COMPANY','BRANCH',
    'TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE','OPERATIONAL_REMINDER','ORGANIZATION',
    'IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY','ORGANIZATION_SUBSCRIPTION'
));
