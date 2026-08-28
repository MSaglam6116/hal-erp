CREATE TABLE sale_selected_commercial_rules (
    id UUID PRIMARY KEY,
    sale_id UUID NOT NULL REFERENCES sales (id),
    commercial_rule_id UUID NOT NULL REFERENCES commercial_charge_definitions (id),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_sale_selected_commercial_rule UNIQUE (sale_id, commercial_rule_id)
);

CREATE INDEX idx_sale_selected_rules_sale ON sale_selected_commercial_rules (sale_id);

CREATE TABLE goods_receipt_selected_commercial_rules (
    id UUID PRIMARY KEY,
    goods_receipt_id UUID NOT NULL REFERENCES goods_receipts (id),
    commercial_rule_id UUID NOT NULL REFERENCES commercial_charge_definitions (id),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_receipt_selected_commercial_rule UNIQUE (goods_receipt_id, commercial_rule_id)
);

CREATE INDEX idx_receipt_selected_rules_receipt
    ON goods_receipt_selected_commercial_rules (goods_receipt_id);
