-- One pre-provider reservation and one non-terminal e-document lifecycle per Sale.
-- Historical FAILED/CANCELLED submissions remain valid and are intentionally not collapsed.

DO $$
BEGIN
    IF EXISTS (
        SELECT sale_id
          FROM einvoice_submissions
         WHERE sale_id IS NOT NULL
           AND status NOT IN ('FAILED', 'CANCELLED')
         GROUP BY sale_id
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION
            'Cannot install per-sale e-document lifecycle uniqueness: duplicate current submissions exist; resolve them before retrying V54';
    END IF;
END $$;

CREATE UNIQUE INDEX uk_einvoice_submissions_sale_current
    ON einvoice_submissions(sale_id)
    WHERE sale_id IS NOT NULL AND status NOT IN ('FAILED', 'CANCELLED');

CREATE TABLE einvoice_sale_issuance_reservations (
    sale_id UUID PRIMARY KEY REFERENCES sales(id),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    reservation_token UUID NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TRIGGER trg_einvoice_sale_issuance_reservation_tenant
    BEFORE INSERT OR UPDATE ON einvoice_sale_issuance_reservations
    FOR EACH ROW EXECUTE FUNCTION enforce_einvoice_submission_sale_tenant();

COMMENT ON TABLE einvoice_sale_issuance_reservations IS
    'Fail-closed ownership of a Sale e-document lifecycle before taxpayer routing or provider send. A row is atomically replaced by the PENDING submission.';
