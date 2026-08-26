CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    username VARCHAR(100) NOT NULL,
    email VARCHAR(150),
    password_hash VARCHAR(255) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_app_users_organization FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT uk_app_users_organization_username UNIQUE (organization_id, username)
);

CREATE INDEX idx_app_users_organization_active ON app_users (organization_id, active);

CREATE TABLE user_roles (
    user_id UUID NOT NULL,
    role VARCHAR(30) NOT NULL,
    PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES app_users (id),
    CONSTRAINT ck_user_roles_role CHECK (
        role IN ('ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING', 'CASHIER')
    )
);

CREATE TABLE user_branch_access (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_user_branch_access_user FOREIGN KEY (user_id) REFERENCES app_users (id),
    CONSTRAINT fk_user_branch_access_branch FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT uk_user_branch_access_user_branch UNIQUE (user_id, branch_id)
);

CREATE INDEX idx_user_branch_access_user ON user_branch_access (user_id);
CREATE INDEX idx_user_branch_access_branch ON user_branch_access (branch_id);
