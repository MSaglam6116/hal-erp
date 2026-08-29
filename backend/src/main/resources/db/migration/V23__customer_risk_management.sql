CREATE TABLE customer_risk_profiles (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id), customer_id UUID NOT NULL REFERENCES customers(id),
 status VARCHAR(20) NOT NULL, reason VARCHAR(500), valid_from DATE, valid_to DATE,
 created_by_user_id UUID NOT NULL REFERENCES app_users(id), updated_by_user_id UUID NOT NULL REFERENCES app_users(id),
 created_at TIMESTAMPTZ NOT NULL, updated_at TIMESTAMPTZ NOT NULL,
 CONSTRAINT uk_customer_risk_profiles_customer UNIQUE(customer_id),
 CONSTRAINT ck_customer_risk_profiles_status CHECK(status IN('NORMAL','WARNING','BLOCKED')),
 CONSTRAINT ck_customer_risk_profiles_reason CHECK((status='NORMAL' AND reason IS NULL) OR (status IN('WARNING','BLOCKED') AND reason IS NOT NULL AND length(btrim(reason))>0)),
 CONSTRAINT ck_customer_risk_profiles_dates CHECK(valid_from IS NULL OR valid_to IS NULL OR valid_from<=valid_to)
);
CREATE INDEX idx_customer_risk_profiles_org_status ON customer_risk_profiles(organization_id,status);
ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_action;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_action CHECK(action IN('CREATE','UPDATE','COMPLETE','CANCEL','REVERSE','ACTIVATE','DEACTIVATE','ACCESS_UPDATE','PASSWORD_RESET','PASSWORD_CHANGE','RISK_UPDATE'));
