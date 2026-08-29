CREATE TABLE treasury_transfers (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id), reference_number VARCHAR(100) NOT NULL,
 source_account_id UUID NOT NULL, destination_account_id UUID NOT NULL, amount NUMERIC(19,2) NOT NULL,
 transfer_date DATE NOT NULL, notes VARCHAR(500), status VARCHAR(20) NOT NULL,
 created_by_user_id UUID NOT NULL REFERENCES app_users(id), created_at TIMESTAMPTZ NOT NULL, updated_at TIMESTAMPTZ NOT NULL,
 CONSTRAINT uk_treasury_transfers_org_reference UNIQUE(organization_id,reference_number),
 CONSTRAINT fk_treasury_transfers_source_scope FOREIGN KEY(source_account_id,organization_id) REFERENCES treasury_accounts(id,organization_id),
 CONSTRAINT fk_treasury_transfers_destination_scope FOREIGN KEY(destination_account_id,organization_id) REFERENCES treasury_accounts(id,organization_id),
 CONSTRAINT ck_treasury_transfers_accounts CHECK(source_account_id<>destination_account_id),
 CONSTRAINT ck_treasury_transfers_amount CHECK(amount>0), CONSTRAINT ck_treasury_transfers_status CHECK(status IN('COMPLETED','REVERSED'))
);
CREATE INDEX idx_treasury_transfers_org_date ON treasury_transfers(organization_id,transfer_date DESC,created_at DESC,id DESC);
ALTER TABLE treasury_movements DROP CONSTRAINT ck_treasury_movements_type;
ALTER TABLE treasury_movements ADD CONSTRAINT ck_treasury_movements_type CHECK(movement_type IN(
 'CUSTOMER_COLLECTION','CUSTOMER_COLLECTION_REVERSAL','PRODUCER_PAYMENT','PRODUCER_PAYMENT_REVERSAL','OPENING_BALANCE',
 'TREASURY_TRANSFER_OUT','TREASURY_TRANSFER_IN','TREASURY_TRANSFER_OUT_REVERSAL','TREASURY_TRANSFER_IN_REVERSAL'));
ALTER TABLE treasury_movements DROP CONSTRAINT ck_treasury_movements_reference;
ALTER TABLE treasury_movements ADD CONSTRAINT ck_treasury_movements_reference CHECK(reference_type IN('CUSTOMER_COLLECTION','PRODUCER_PAYMENT','TREASURY_OPENING_BALANCE','TREASURY_TRANSFER'));
ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK(entity_type IN('GOODS_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT','STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER'));
