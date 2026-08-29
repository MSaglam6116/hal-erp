CREATE TABLE treasury_accounts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    account_type VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_treasury_accounts_organization FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_treasury_accounts_branch FOREIGN KEY (branch_id) REFERENCES branches(id),
    CONSTRAINT uk_treasury_accounts_org_code UNIQUE (organization_id, code),
    CONSTRAINT uk_treasury_accounts_id_org UNIQUE (id, organization_id),
    CONSTRAINT ck_treasury_accounts_type CHECK (account_type IN ('CASH','BANK','POS','OTHER'))
);
CREATE INDEX idx_treasury_accounts_org_scope ON treasury_accounts(organization_id, branch_id, active, name);

CREATE TABLE treasury_movements (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    treasury_account_id UUID NOT NULL,
    branch_id UUID,
    movement_type VARCHAR(50) NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    movement_date DATE NOT NULL,
    reference_type VARCHAR(50) NOT NULL,
    reference_id UUID NOT NULL,
    description VARCHAR(500),
    created_by_user_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_treasury_movements_organization FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_treasury_movements_account_scope FOREIGN KEY (treasury_account_id, organization_id) REFERENCES treasury_accounts(id, organization_id),
    CONSTRAINT fk_treasury_movements_branch FOREIGN KEY (branch_id) REFERENCES branches(id),
    CONSTRAINT fk_treasury_movements_actor FOREIGN KEY (created_by_user_id) REFERENCES app_users(id),
    CONSTRAINT uk_treasury_movements_provenance UNIQUE (reference_type, reference_id, movement_type, treasury_account_id),
    CONSTRAINT ck_treasury_movements_type CHECK (movement_type IN ('CUSTOMER_COLLECTION','CUSTOMER_COLLECTION_REVERSAL','PRODUCER_PAYMENT','PRODUCER_PAYMENT_REVERSAL','OPENING_BALANCE')),
    CONSTRAINT ck_treasury_movements_reference CHECK (reference_type IN ('CUSTOMER_COLLECTION','PRODUCER_PAYMENT','TREASURY_OPENING_BALANCE')),
    CONSTRAINT ck_treasury_movements_amount CHECK (amount <> 0)
);
CREATE INDEX idx_treasury_movements_account_order ON treasury_movements(treasury_account_id, movement_date DESC, created_at DESC, id DESC);
CREATE INDEX idx_treasury_movements_reference ON treasury_movements(reference_type, reference_id);

CREATE FUNCTION prevent_treasury_movement_mutation() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'treasury_movements is append-only'; END;
$$;
CREATE TRIGGER trg_treasury_movements_append_only BEFORE UPDATE OR DELETE ON treasury_movements
FOR EACH ROW EXECUTE FUNCTION prevent_treasury_movement_mutation();

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT','STOCK_ADJUSTMENT','STOCK_TRANSFER',
    'CUSTOMER','PRODUCER','PRODUCT','COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT'
));
