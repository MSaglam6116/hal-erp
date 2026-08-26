CREATE TABLE producers (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    producer_type VARCHAR(20) NOT NULL,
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
    CONSTRAINT fk_producers_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT ck_producers_type
        CHECK (producer_type IN ('INDIVIDUAL', 'COMPANY'))
);

CREATE INDEX idx_producers_organization_active
    ON producers (organization_id, active);
CREATE INDEX idx_producers_organization_name
    ON producers (organization_id, name);

CREATE TABLE products (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(100),
    default_unit VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_products_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT uk_products_organization_code UNIQUE (organization_id, code),
    CONSTRAINT ck_products_default_unit
        CHECK (default_unit IN ('KG', 'PIECE', 'CRATE', 'BOX', 'BAG'))
);

CREATE INDEX idx_products_organization_active
    ON products (organization_id, active);
CREATE INDEX idx_products_organization_name
    ON products (organization_id, name);
