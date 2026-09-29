-- Serialize e-Archive cancellation before the provider side effect without holding a DB
-- transaction across the remote SOAP call. Historical submission rows remain unchanged.

ALTER TABLE einvoice_submissions ADD COLUMN cancellation_token UUID;
ALTER TABLE einvoice_submissions ADD COLUMN cancellation_reason VARCHAR(300);
ALTER TABLE einvoice_submissions ADD COLUMN cancellation_requested_at TIMESTAMPTZ;

ALTER TABLE einvoice_submissions DROP CONSTRAINT ck_einvoice_submissions_status;
ALTER TABLE einvoice_submissions ADD CONSTRAINT ck_einvoice_submissions_status CHECK (status IN (
    'PENDING','PROCESSING','SUCCESS','FAILED','RETRY_WAIT','CANCELLATION_PENDING','CANCELLED'
));

ALTER TABLE einvoice_submissions ADD CONSTRAINT ck_einvoice_submissions_cancellation_claim CHECK (
    (status = 'CANCELLATION_PENDING'
        AND cancellation_token IS NOT NULL
        AND cancellation_reason IS NOT NULL
        AND length(btrim(cancellation_reason)) > 0
        AND cancellation_requested_at IS NOT NULL)
    OR (status <> 'CANCELLATION_PENDING' AND cancellation_token IS NULL)
);

CREATE UNIQUE INDEX uk_einvoice_submissions_cancellation_token
    ON einvoice_submissions(cancellation_token)
    WHERE cancellation_token IS NOT NULL;

COMMENT ON COLUMN einvoice_submissions.cancellation_token IS
    'Owner token for the one request permitted to cross the e-Archive cancellation provider boundary.';
COMMENT ON COLUMN einvoice_submissions.cancellation_reason IS
    'Validated cancellation reason, maximum 300 characters; retained after confirmed cancellation.';
