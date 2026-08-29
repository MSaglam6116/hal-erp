ALTER TABLE customer_collections ADD COLUMN treasury_account_id UUID;
ALTER TABLE customer_collections ADD CONSTRAINT fk_customer_collections_treasury_scope
    FOREIGN KEY (treasury_account_id, organization_id) REFERENCES treasury_accounts (id, organization_id);
CREATE INDEX idx_customer_collections_treasury_account ON customer_collections (treasury_account_id)
    WHERE treasury_account_id IS NOT NULL;

ALTER TABLE producer_payments ADD COLUMN treasury_account_id UUID;
ALTER TABLE producer_payments ADD CONSTRAINT fk_producer_payments_treasury_scope
    FOREIGN KEY (treasury_account_id, organization_id) REFERENCES treasury_accounts (id, organization_id);
CREATE INDEX idx_producer_payments_treasury_account ON producer_payments (treasury_account_id)
    WHERE treasury_account_id IS NOT NULL;
