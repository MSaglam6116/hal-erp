CREATE TABLE operational_notes (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID REFERENCES branches(id),
    entity_type VARCHAR(30) NOT NULL CHECK (entity_type IN ('CUSTOMER','PRODUCER','SALE','GOODS_RECEIPT','STOCK_TRANSFER','TREASURY_ACCOUNT','PRODUCT')),
    entity_id UUID NOT NULL,
    title VARCHAR(150),
    content VARCHAR(2000) NOT NULL CHECK (length(trim(content)) > 0),
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ
);

CREATE INDEX idx_operational_notes_entity
    ON operational_notes (organization_id, entity_type, entity_id, archived_at, created_at DESC);

CREATE TABLE operational_reminders (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID REFERENCES branches(id),
    entity_type VARCHAR(30) CHECK (entity_type IS NULL OR entity_type IN ('CUSTOMER','PRODUCER','SALE','GOODS_RECEIPT','STOCK_TRANSFER','TREASURY_ACCOUNT','PRODUCT')),
    entity_id UUID,
    title VARCHAR(150) NOT NULL CHECK (length(trim(title)) > 0),
    description VARCHAR(2000),
    due_at TIMESTAMPTZ NOT NULL,
    priority VARCHAR(10) NOT NULL CHECK (priority IN ('LOW','NORMAL','HIGH')),
    status VARCHAR(12) NOT NULL CHECK (status IN ('OPEN','COMPLETED','CANCELLED')),
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    assigned_to_user_id UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_operational_reminder_entity_pair CHECK ((entity_type IS NULL) = (entity_id IS NULL))
);

CREATE INDEX idx_operational_reminders_assignee_due
    ON operational_reminders (organization_id, assigned_to_user_id, status, due_at);
CREATE INDEX idx_operational_reminders_entity
    ON operational_reminders (organization_id, entity_type, entity_id);
CREATE INDEX idx_operational_reminders_branch_due
    ON operational_reminders (organization_id, branch_id, status, due_at);

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK(entity_type IN(
    'GOODS_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT','STOCK_ADJUSTMENT','STOCK_TRANSFER',
    'CUSTOMER','PRODUCER','PRODUCT','COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT',
    'TREASURY_TRANSFER','OPERATIONAL_NOTE','OPERATIONAL_REMINDER'));
