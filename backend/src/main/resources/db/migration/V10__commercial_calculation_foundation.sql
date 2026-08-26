CREATE TABLE commercial_charge_definitions (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    charge_type VARCHAR(30) NOT NULL,
    calculation_type VARCHAR(20) NOT NULL,
    rate NUMERIC(9, 4),
    fixed_amount NUMERIC(19, 2),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_charge_definitions_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT uk_charge_definitions_organization_code UNIQUE (organization_id, code),
    CONSTRAINT ck_charge_definitions_charge_type
        CHECK (charge_type IN ('COMMISSION', 'MARKET_FEE', 'SERVICE_FEE', 'OTHER')),
    CONSTRAINT ck_charge_definitions_calculation_type
        CHECK (calculation_type IN ('PERCENTAGE', 'FIXED')),
    CONSTRAINT ck_charge_definitions_values CHECK (
        (calculation_type = 'PERCENTAGE' AND rate IS NOT NULL AND rate >= 0 AND fixed_amount IS NULL)
        OR
        (calculation_type = 'FIXED' AND fixed_amount IS NOT NULL AND fixed_amount >= 0 AND rate IS NULL)
    )
);

CREATE INDEX idx_charge_definitions_organization_active
    ON commercial_charge_definitions (organization_id, active);

ALTER TABLE sales
    ADD COLUMN charge_total NUMERIC(19, 2) NOT NULL DEFAULT 0.00;

ALTER TABLE goods_receipts
    ADD COLUMN purchase_subtotal NUMERIC(19, 2);

CREATE TABLE sale_charges (
    id UUID PRIMARY KEY,
    sale_id UUID NOT NULL,
    charge_definition_id UUID,
    charge_code VARCHAR(50) NOT NULL,
    charge_name VARCHAR(150) NOT NULL,
    charge_type VARCHAR(30) NOT NULL,
    calculation_type VARCHAR(20) NOT NULL,
    rate NUMERIC(9, 4),
    fixed_amount NUMERIC(19, 2),
    base_amount NUMERIC(19, 2) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_sale_charges_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_sale_charges_definition
        FOREIGN KEY (charge_definition_id) REFERENCES commercial_charge_definitions (id),
    CONSTRAINT uk_sale_charges_definition UNIQUE (sale_id, charge_definition_id),
    CONSTRAINT ck_sale_charges_values CHECK (
        base_amount >= 0 AND amount >= 0 AND (
            (calculation_type = 'PERCENTAGE' AND rate IS NOT NULL AND rate >= 0 AND fixed_amount IS NULL)
            OR
            (calculation_type = 'FIXED' AND fixed_amount IS NOT NULL AND fixed_amount >= 0 AND rate IS NULL)
        )
    ),
    CONSTRAINT ck_sale_charges_types CHECK (
        charge_type IN ('COMMISSION', 'MARKET_FEE', 'SERVICE_FEE', 'OTHER')
        AND calculation_type IN ('PERCENTAGE', 'FIXED')
    )
);

CREATE INDEX idx_sale_charges_sale ON sale_charges (sale_id);

CREATE TABLE goods_receipt_charges (
    id UUID PRIMARY KEY,
    goods_receipt_id UUID NOT NULL,
    charge_definition_id UUID,
    charge_code VARCHAR(50) NOT NULL,
    charge_name VARCHAR(150) NOT NULL,
    charge_type VARCHAR(30) NOT NULL,
    calculation_type VARCHAR(20) NOT NULL,
    rate NUMERIC(9, 4),
    fixed_amount NUMERIC(19, 2),
    base_amount NUMERIC(19, 2) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_receipt_charges_receipt FOREIGN KEY (goods_receipt_id) REFERENCES goods_receipts (id),
    CONSTRAINT fk_receipt_charges_definition
        FOREIGN KEY (charge_definition_id) REFERENCES commercial_charge_definitions (id),
    CONSTRAINT uk_receipt_charges_definition UNIQUE (goods_receipt_id, charge_definition_id),
    CONSTRAINT ck_receipt_charges_values CHECK (
        base_amount >= 0 AND amount >= 0 AND (
            (calculation_type = 'PERCENTAGE' AND rate IS NOT NULL AND rate >= 0 AND fixed_amount IS NULL)
            OR
            (calculation_type = 'FIXED' AND fixed_amount IS NOT NULL AND fixed_amount >= 0 AND rate IS NULL)
        )
    ),
    CONSTRAINT ck_receipt_charges_types CHECK (
        charge_type IN ('COMMISSION', 'MARKET_FEE', 'SERVICE_FEE', 'OTHER')
        AND calculation_type IN ('PERCENTAGE', 'FIXED')
    )
);

CREATE INDEX idx_receipt_charges_receipt ON goods_receipt_charges (goods_receipt_id);
