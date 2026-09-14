-- A client submission is distinct from business identity/numbering. Database arbitration is
-- required across concurrent requests/server instances, including a committed but lost response.
-- Failed business transactions roll back this receipt as well, so the same key remains retryable.
CREATE TABLE create_submissions (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES organizations(id),
    actor_user_id uuid NOT NULL,
    operation varchar(160) NOT NULL,
    request_key uuid NOT NULL,
    request_hash varchar(64) NOT NULL,
    response_json jsonb,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_create_submission_actor_scope FOREIGN KEY (actor_user_id, organization_id) REFERENCES app_users(id, organization_id),
    CONSTRAINT uq_create_submission UNIQUE (organization_id, actor_user_id, operation, request_key)
);
