CREATE TABLE customers (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    customer_type VARCHAR(20) NOT NULL,
    name VARCHAR(200) NOT NULL,
    national_id VARCHAR(11),
    tax_number VARCHAR(20),
    tax_office VARCHAR(100),
    phone VARCHAR(30),
    email VARCHAR(150),
    city VARCHAR(100),
    district VARCHAR(100),
    address VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_customers_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT ck_customers_type
        CHECK (customer_type IN ('INDIVIDUAL', 'COMPANY'))
);

CREATE INDEX idx_customers_organization_active
    ON customers (organization_id, active);
CREATE INDEX idx_customers_organization_name
    ON customers (organization_id, name);
