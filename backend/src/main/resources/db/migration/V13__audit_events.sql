CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID,
    actor_user_id UUID,
    entity_type VARCHAR(40) NOT NULL,
    entity_id UUID NOT NULL,
    action VARCHAR(30) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    metadata_json JSONB,
    CONSTRAINT fk_audit_events_organization FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_audit_events_branch FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT fk_audit_events_actor FOREIGN KEY (actor_user_id) REFERENCES app_users (id),
    CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
        'GOODS_RECEIPT', 'SALE', 'CUSTOMER_COLLECTION', 'PRODUCER_PAYMENT',
        'STOCK_ADJUSTMENT', 'STOCK_TRANSFER', 'CUSTOMER', 'PRODUCER', 'PRODUCT',
        'COMMERCIAL_RULE', 'USER', 'COMPANY', 'BRANCH'
    )),
    CONSTRAINT ck_audit_events_action CHECK (action IN (
        'CREATE', 'UPDATE', 'COMPLETE', 'CANCEL', 'REVERSE', 'ACTIVATE',
        'DEACTIVATE', 'ACCESS_UPDATE', 'PASSWORD_RESET', 'PASSWORD_CHANGE'
    ))
);

CREATE INDEX idx_audit_events_organization_occurred
    ON audit_events (organization_id, occurred_at DESC, id DESC);
CREATE INDEX idx_audit_events_entity
    ON audit_events (organization_id, entity_type, entity_id, occurred_at DESC, id DESC);
CREATE INDEX idx_audit_events_actor
    ON audit_events (organization_id, actor_user_id, occurred_at DESC, id DESC);
CREATE INDEX idx_audit_events_branch
    ON audit_events (branch_id, occurred_at DESC, id DESC)
    WHERE branch_id IS NOT NULL;

CREATE FUNCTION prevent_audit_event_mutation()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'audit_events is append-only';
END;
$$;

CREATE TRIGGER trg_audit_events_append_only
    BEFORE UPDATE OR DELETE ON audit_events
    FOR EACH ROW EXECUTE FUNCTION prevent_audit_event_mutation();
