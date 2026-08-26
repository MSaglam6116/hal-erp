CREATE TABLE organizations (
    id UUID PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    code VARCHAR(50) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_organizations_code UNIQUE (code)
);

CREATE TABLE companies (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    name VARCHAR(150) NOT NULL,
    legal_name VARCHAR(200),
    tax_number VARCHAR(20),
    tax_office VARCHAR(100),
    phone VARCHAR(30),
    email VARCHAR(150),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_companies_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id)
);

CREATE TABLE branches (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    name VARCHAR(150) NOT NULL,
    code VARCHAR(50) NOT NULL,
    city VARCHAR(100) NOT NULL,
    district VARCHAR(100),
    address VARCHAR(500),
    phone VARCHAR(30),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_branches_company
        FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT uk_branches_company_code UNIQUE (company_id, code)
);

CREATE INDEX idx_organizations_active ON organizations (active);
CREATE INDEX idx_companies_organization_active ON companies (organization_id, active);
CREATE INDEX idx_branches_company_active ON branches (company_id, active);
