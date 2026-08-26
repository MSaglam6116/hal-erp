CREATE TABLE customer_collections (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    company_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    collection_date DATE NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    reference_number VARCHAR(100),
    notes VARCHAR(500),
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_customer_collections_organization FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_customer_collections_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_customer_collections_branch FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT fk_customer_collections_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT ck_customer_collections_amount CHECK (amount > 0),
    CONSTRAINT ck_customer_collections_method CHECK (payment_method IN ('CASH', 'BANK_TRANSFER', 'CREDIT_CARD', 'OTHER')),
    CONSTRAINT ck_customer_collections_status CHECK (status IN ('COMPLETED', 'CANCELLED'))
);

CREATE INDEX idx_customer_collections_customer_date
    ON customer_collections (customer_id, collection_date DESC);
CREATE INDEX idx_customer_collections_branch_date
    ON customer_collections (branch_id, collection_date DESC);

CREATE TABLE producer_payments (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    company_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    producer_id UUID NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    payment_date DATE NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    reference_number VARCHAR(100),
    notes VARCHAR(500),
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_producer_payments_organization FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_producer_payments_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_producer_payments_branch FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT fk_producer_payments_producer FOREIGN KEY (producer_id) REFERENCES producers (id),
    CONSTRAINT ck_producer_payments_amount CHECK (amount > 0),
    CONSTRAINT ck_producer_payments_method CHECK (payment_method IN ('CASH', 'BANK_TRANSFER', 'CREDIT_CARD', 'OTHER')),
    CONSTRAINT ck_producer_payments_status CHECK (status IN ('COMPLETED', 'CANCELLED'))
);

CREATE INDEX idx_producer_payments_producer_date
    ON producer_payments (producer_id, payment_date DESC);
CREATE INDEX idx_producer_payments_branch_date
    ON producer_payments (branch_id, payment_date DESC);
