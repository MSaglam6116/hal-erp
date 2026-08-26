ALTER TABLE commercial_charge_definitions
    ADD COLUMN transaction_type VARCHAR(30),
    ADD COLUMN effect VARCHAR(10),
    ADD COLUMN base_type VARCHAR(30),
    ADD COLUMN auto_apply BOOLEAN,
    ADD COLUMN effective_from DATE,
    ADD COLUMN effective_to DATE;

ALTER TABLE commercial_charge_definitions
    ADD CONSTRAINT ck_charge_definitions_applicability CHECK (
        (transaction_type IS NULL AND effect IS NULL AND base_type IS NULL
            AND auto_apply IS NULL AND effective_from IS NULL AND effective_to IS NULL)
        OR
        (transaction_type IS NOT NULL AND effect IS NOT NULL AND base_type IS NOT NULL
            AND auto_apply IS NOT NULL AND effective_from IS NOT NULL
            AND transaction_type IN ('SALE', 'GOODS_RECEIPT')
            AND effect IN ('ADD', 'DEDUCT')
            AND base_type IN ('SALE_SUBTOTAL', 'PURCHASE_SUBTOTAL')
            AND ((transaction_type = 'SALE' AND base_type = 'SALE_SUBTOTAL')
                OR (transaction_type = 'GOODS_RECEIPT' AND base_type = 'PURCHASE_SUBTOTAL'))
            AND (effective_to IS NULL OR effective_to >= effective_from))
    ),
    ADD CONSTRAINT ck_charge_definitions_positive_value CHECK (
        transaction_type IS NULL
        OR (calculation_type = 'PERCENTAGE' AND rate > 0)
        OR (calculation_type = 'FIXED' AND fixed_amount > 0)
    );

CREATE INDEX idx_charge_definitions_auto_resolution
    ON commercial_charge_definitions
        (organization_id, transaction_type, effective_from, effective_to, code, id)
    WHERE active = TRUE AND auto_apply = TRUE;

ALTER TABLE sale_charges
    ADD COLUMN transaction_type VARCHAR(30),
    ADD COLUMN effect VARCHAR(10),
    ADD COLUMN base_type VARCHAR(30),
    ADD COLUMN signed_amount NUMERIC(19, 2);

ALTER TABLE sale_charges
    ADD CONSTRAINT ck_sale_charges_dynamic_snapshot CHECK (
        (transaction_type IS NULL AND effect IS NULL AND base_type IS NULL AND signed_amount IS NULL)
        OR
        (transaction_type = 'SALE' AND effect IN ('ADD', 'DEDUCT')
            AND base_type = 'SALE_SUBTOTAL'
            AND signed_amount = CASE WHEN effect = 'ADD' THEN amount ELSE -amount END)
    );

ALTER TABLE goods_receipt_charges
    ADD COLUMN transaction_type VARCHAR(30),
    ADD COLUMN effect VARCHAR(10),
    ADD COLUMN base_type VARCHAR(30),
    ADD COLUMN signed_amount NUMERIC(19, 2);

ALTER TABLE goods_receipt_charges
    ADD CONSTRAINT ck_receipt_charges_dynamic_snapshot CHECK (
        (transaction_type IS NULL AND effect IS NULL AND base_type IS NULL AND signed_amount IS NULL)
        OR
        (transaction_type = 'GOODS_RECEIPT' AND effect IN ('ADD', 'DEDUCT')
            AND base_type = 'PURCHASE_SUBTOTAL'
            AND signed_amount = CASE WHEN effect = 'ADD' THEN amount ELSE -amount END)
    );

ALTER TABLE goods_receipts
    ADD COLUMN charge_total NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN producer_payable_amount NUMERIC(19, 2);
