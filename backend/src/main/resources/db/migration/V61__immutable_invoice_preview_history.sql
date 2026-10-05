-- No historical VAT backfill: legacy issued documents have no trustworthy snapshot.
ALTER TABLE einvoice_submissions ADD COLUMN preview_intent JSONB;
ALTER TABLE einvoice_submissions ADD COLUMN issued_preview JSONB;
ALTER TABLE einvoice_submissions ADD COLUMN preview_version SMALLINT;

ALTER TABLE einvoice_submissions ADD CONSTRAINT ck_einvoice_preview_identity CHECK (
    (preview_intent IS NULL OR (
        jsonb_typeof(preview_intent) = 'object'
        AND sale_id IS NOT NULL
        AND preview_intent->>'saleId' = sale_id::text
        AND preview_intent->>'invoiceNumber' = invoice_number
        AND upper(preview_intent->>'ettn') = upper(invoice_uuid)
        AND preview_intent ?& ARRAY['lines', 'totals', 'seller', 'buyer', 'taxBreakdown', 'amountInWords']) IS TRUE)
    AND (issued_preview IS NULL OR (
        jsonb_typeof(issued_preview) = 'object'
        AND sale_id IS NOT NULL
        AND issued_preview->>'saleId' = sale_id::text
        AND issued_preview->>'invoiceNumber' = invoice_number
        AND upper(issued_preview->>'ettn') = upper(invoice_uuid)
        AND issued_preview ?& ARRAY['lines', 'totals', 'seller', 'buyer', 'taxBreakdown', 'amountInWords']) IS TRUE)
);
ALTER TABLE einvoice_submissions ADD CONSTRAINT ck_einvoice_preview_version CHECK (
    (preview_version IS NULL AND preview_intent IS NULL AND issued_preview IS NULL)
    OR (preview_version IS NOT NULL AND preview_version = 1 AND sale_id IS NOT NULL
        AND (preview_intent IS NOT NULL OR issued_preview IS NOT NULL OR status = 'FAILED'))
);

CREATE FUNCTION protect_einvoice_preview_history() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.issued_preview IS NOT NULL THEN
            RAISE EXCEPTION 'Issued invoice history cannot be deleted';
        END IF;
        RETURN OLD;
    END IF;
    IF TG_OP = 'UPDATE' THEN
        IF OLD.preview_version IS NOT NULL AND NEW.preview_version IS DISTINCT FROM OLD.preview_version THEN
            RAISE EXCEPTION 'Invoice history version is immutable';
        END IF;
        IF OLD.issued_preview IS NOT NULL AND
           (NEW.issued_preview IS DISTINCT FROM OLD.issued_preview
            OR NEW.sale_id IS DISTINCT FROM OLD.sale_id
            OR NEW.organization_id IS DISTINCT FROM OLD.organization_id
            OR NEW.invoice_number IS DISTINCT FROM OLD.invoice_number
            OR NEW.invoice_uuid IS DISTINCT FROM OLD.invoice_uuid) THEN
            RAISE EXCEPTION 'Issued invoice history is immutable';
        END IF;
        IF OLD.preview_intent IS NOT NULL AND NEW.preview_intent IS DISTINCT FROM OLD.preview_intent
           AND NOT (NEW.preview_intent IS NULL AND
               (NEW.status = 'FAILED' OR NEW.issued_preview = OLD.preview_intent)) THEN
            RAISE EXCEPTION 'Invoice send intent is already owned';
        END IF;
        IF NEW.preview_version IS NOT NULL AND NEW.status = 'SUCCESS' AND NEW.issued_preview IS NULL THEN
            RAISE EXCEPTION 'Accepted invoice requires its owned snapshot';
        END IF;
        IF OLD.issued_preview IS NULL AND NEW.issued_preview IS NOT NULL
           AND (OLD.preview_intent IS NULL OR NEW.issued_preview IS DISTINCT FROM OLD.preview_intent) THEN
            RAISE EXCEPTION 'Issued snapshot must match the owned send intent';
        END IF;
    END IF;
    IF TG_OP = 'INSERT' AND NEW.issued_preview IS NOT NULL THEN
        RAISE EXCEPTION 'Issued history must be promoted from an owned send intent';
    END IF;
    IF NEW.issued_preview IS NOT NULL AND NEW.status NOT IN ('SUCCESS', 'CANCELLATION_PENDING', 'CANCELLED') THEN
        RAISE EXCEPTION 'Unaccepted invoice cannot have issued history';
    END IF;
    IF NEW.preview_version IS NOT NULL AND NEW.status = 'SUCCESS' AND NEW.issued_preview IS NULL THEN
        RAISE EXCEPTION 'Accepted invoice requires its owned snapshot';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_einvoice_preview_history
    BEFORE INSERT OR UPDATE OR DELETE ON einvoice_submissions
    FOR EACH ROW EXECUTE FUNCTION protect_einvoice_preview_history();

COMMENT ON COLUMN einvoice_submissions.preview_intent IS
    'Owned pre-dispatch preview values; retained during uncertain outcomes, never represented as accepted history.';
COMMENT ON COLUMN einvoice_submissions.issued_preview IS
    'Immutable accepted invoice preview contract. NULL for legacy history that cannot be reconstructed truthfully.';
