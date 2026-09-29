-- Mega 2: freeze the exact local input evidence behind a rüsum assessment. Legacy rows remain
-- explicitly UNKNOWN (both columns null); no regulatory fact is inferred or backfilled.
ALTER TABLE hks_rusum_assessments
    ADD COLUMN input_notification_id UUID,
    ADD COLUMN input_evidence_hash VARCHAR(64),
    ADD CONSTRAINT fk_hks_rusum_assessment_input_notification
        FOREIGN KEY(input_notification_id, organization_id)
        REFERENCES hks_notifications(id, organization_id),
    ADD CONSTRAINT ck_hks_rusum_assessment_input_evidence CHECK (
        (input_notification_id IS NULL AND input_evidence_hash IS NULL)
        OR (input_notification_id IS NOT NULL AND input_evidence_hash IS NOT NULL
            AND length(input_evidence_hash) = 64)
    );

CREATE INDEX idx_hks_rusum_assessment_input_notification
    ON hks_rusum_assessments(organization_id, input_notification_id);

CREATE FUNCTION protect_hks_rusum_assessment_input_evidence() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.input_notification_id IS DISTINCT FROM NEW.input_notification_id
        OR OLD.input_evidence_hash IS DISTINCT FROM NEW.input_evidence_hash
    THEN
        RAISE EXCEPTION 'HKS rüsum assessment input evidence is immutable' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER trg_hks_rusum_assessment_protect_input_evidence
    BEFORE UPDATE ON hks_rusum_assessments
    FOR EACH ROW EXECUTE FUNCTION protect_hks_rusum_assessment_input_evidence();

COMMENT ON COLUMN hks_rusum_assessments.input_notification_id IS
    'Immutable notification whose local location/product/quantity evidence produced this assessment; NULL means legacy unproven provenance.';
COMMENT ON COLUMN hks_rusum_assessments.input_evidence_hash IS
    'SHA-256 of locally authoritative material assessment inputs; never raw provider payload or secret data.';
