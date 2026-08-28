ALTER TABLE app_users ADD COLUMN security_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE app_users ADD CONSTRAINT ck_app_users_security_version
    CHECK (security_version >= 0);
