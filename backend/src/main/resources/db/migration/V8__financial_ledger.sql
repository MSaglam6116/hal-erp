CREATE TABLE financial_accounts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    party_type VARCHAR(20) NOT NULL,
    party_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_financial_accounts_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT uk_financial_accounts_party UNIQUE (organization_id, party_type, party_id),
    CONSTRAINT uk_financial_accounts_id_organization UNIQUE (id, organization_id),
    CONSTRAINT ck_financial_accounts_party_type CHECK (party_type IN ('CUSTOMER', 'PRODUCER'))
);

CREATE INDEX idx_financial_accounts_party_lookup
    ON financial_accounts (party_type, party_id);

CREATE TABLE financial_movements (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    financial_account_id UUID NOT NULL,
    movement_type VARCHAR(40) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    movement_date DATE NOT NULL,
    reference_type VARCHAR(50) NOT NULL,
    reference_id UUID NOT NULL,
    description VARCHAR(500),
    reversal_of_movement_id UUID,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_financial_movements_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_financial_movements_account_scope
        FOREIGN KEY (financial_account_id, organization_id)
        REFERENCES financial_accounts (id, organization_id),
    CONSTRAINT fk_financial_movements_reversal
        FOREIGN KEY (reversal_of_movement_id) REFERENCES financial_movements (id),
    CONSTRAINT uk_financial_movements_source
        UNIQUE (reference_type, reference_id, movement_type),
    CONSTRAINT uk_financial_movements_reversal UNIQUE (reversal_of_movement_id),
    CONSTRAINT ck_financial_movements_type CHECK (movement_type IN (
        'CUSTOMER_SALE', 'CUSTOMER_COLLECTION', 'CUSTOMER_SALE_REVERSAL',
        'CUSTOMER_COLLECTION_REVERSAL', 'PRODUCER_PURCHASE', 'PRODUCER_PAYMENT',
        'PRODUCER_PURCHASE_REVERSAL', 'PRODUCER_PAYMENT_REVERSAL'
    )),
    CONSTRAINT ck_financial_movements_sign CHECK (
        (movement_type IN ('CUSTOMER_SALE', 'CUSTOMER_COLLECTION_REVERSAL',
                           'PRODUCER_PURCHASE', 'PRODUCER_PAYMENT_REVERSAL') AND amount >= 0)
        OR
        (movement_type IN ('CUSTOMER_COLLECTION', 'CUSTOMER_SALE_REVERSAL',
                           'PRODUCER_PAYMENT', 'PRODUCER_PURCHASE_REVERSAL') AND amount <= 0)
    ),
    CONSTRAINT ck_financial_movements_reversal_link CHECK (
        (movement_type IN ('CUSTOMER_SALE_REVERSAL', 'CUSTOMER_COLLECTION_REVERSAL',
                           'PRODUCER_PURCHASE_REVERSAL', 'PRODUCER_PAYMENT_REVERSAL')
         AND reversal_of_movement_id IS NOT NULL)
        OR
        (movement_type IN ('CUSTOMER_SALE', 'CUSTOMER_COLLECTION',
                           'PRODUCER_PURCHASE', 'PRODUCER_PAYMENT')
         AND reversal_of_movement_id IS NULL)
    )
);

CREATE INDEX idx_financial_movements_account_order
    ON financial_movements (financial_account_id, movement_date DESC, created_at DESC, id DESC);
CREATE INDEX idx_financial_movements_reference
    ON financial_movements (reference_type, reference_id);
