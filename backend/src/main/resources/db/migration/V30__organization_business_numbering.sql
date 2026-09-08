-- Central operational numbering. UUID primary/foreign keys and semantic/external codes are unchanged.
CREATE TABLE business_number_types (
    number_type VARCHAR(40) PRIMARY KEY,
    table_name VARCHAR(63) NOT NULL UNIQUE,
    column_name VARCHAR(63) NOT NULL,
    prefix VARCHAR(10) NOT NULL UNIQUE CHECK (prefix ~ '^[A-Z]+$'),
    padding SMALLINT NOT NULL DEFAULT 6 CHECK (padding BETWEEN 1 AND 18),
    legacy_pattern TEXT NOT NULL
);

INSERT INTO business_number_types(number_type, table_name, column_name, prefix, legacy_pattern) VALUES
 ('SALE', 'sales', 'sale_number', 'STS', '^(?:STS|SALE)-([0-9]+)$'),
 ('GOODS_RECEIPT', 'goods_receipts', 'receipt_number', 'MKB', '^(?:MKB|GR|RECEIPT)-([0-9]+)$'),
 ('LOT', 'lots', 'lot_number', 'LOT', '^(?:LOT-|(?:LOT|ADJ|TRF|OPN)-[0-9]{4}-.+-)([0-9]+)$'),
 ('CUSTOMER', 'customers', 'business_number', 'MUS', '^MUS-([0-9]+)$'),
 ('PRODUCER', 'producers', 'business_number', 'URE', '^URE-([0-9]+)$'),
 ('CUSTOMER_COLLECTION', 'customer_collections', 'business_number', 'THS', '^THS-([0-9]+)$'),
 ('PRODUCER_PAYMENT', 'producer_payments', 'business_number', 'ODM', '^ODM-([0-9]+)$'),
 ('STOCK_ADJUSTMENT', 'stock_adjustments', 'business_number', 'SDZ', '^SDZ-([0-9]+)$'),
 ('STOCK_TRANSFER', 'stock_transfers', 'transfer_number', 'STR', '^(?:STR|TRF)-([0-9]+)$'),
 ('TREASURY_TRANSFER', 'treasury_transfers', 'reference_number', 'KTR', '^(?:KTR|TRF)-([0-9]+)$');

CREATE TABLE business_number_sequences (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    number_type VARCHAR(40) NOT NULL REFERENCES business_number_types(number_type),
    current_value BIGINT NOT NULL CHECK (current_value >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT current_timestamp,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT current_timestamp,
    CONSTRAINT uk_business_number_sequence UNIQUE (organization_id, number_type)
);

-- A single atomic allocator, used by every document insert. No MAX()+1 in a live creation path.
CREATE FUNCTION next_business_number(p_organization_id UUID, p_number_type VARCHAR)
RETURNS TEXT LANGUAGE plpgsql AS $$
DECLARE definition business_number_types%ROWTYPE; allocated BIGINT; digits TEXT;
BEGIN
    SELECT * INTO STRICT definition FROM business_number_types WHERE number_type = p_number_type;
    INSERT INTO business_number_sequences(organization_id, number_type, current_value)
    VALUES (p_organization_id, p_number_type, 1)
    ON CONFLICT (organization_id, number_type) DO UPDATE
      SET current_value = business_number_sequences.current_value + 1, updated_at = clock_timestamp()
    RETURNING current_value INTO allocated;
    digits := allocated::TEXT;
    -- PostgreSQL lpad truncates if given a smaller width. Never truncate a seven-plus-digit number.
    RETURN definition.prefix || '-' || lpad(digits, greatest(definition.padding, length(digits)), '0');
END $$;

ALTER TABLE customers ADD COLUMN business_number VARCHAR(100);
ALTER TABLE producers ADD COLUMN business_number VARCHAR(100);
ALTER TABLE customer_collections ADD COLUMN business_number VARCHAR(100);
ALTER TABLE producer_payments ADD COLUMN business_number VARCHAR(100);
ALTER TABLE stock_adjustments ADD COLUMN business_number VARCHAR(100);

-- Preflight before adding stronger organization-level uniqueness. Never rewrite valid history.
DO $$
DECLARE definition RECORD; duplicates BIGINT; highest NUMERIC;
BEGIN
    FOR definition IN SELECT * FROM business_number_types ORDER BY number_type LOOP
        EXECUTE format('SELECT count(*) FROM (SELECT organization_id, %I FROM %I WHERE nullif(btrim(%I), '''') IS NOT NULL GROUP BY organization_id, %I HAVING count(*) > 1) d',
            definition.column_name, definition.table_name, definition.column_name, definition.column_name) INTO duplicates;
        IF duplicates > 0 THEN
            RAISE EXCEPTION 'Business numbering migration: % has % duplicate organization-scoped reference groups', definition.table_name, duplicates
                USING HINT = 'Investigate the historical duplicates in organization_id + document reference. Migration does not renumber or discard them.';
        END IF;
        -- MAX is used only once during migration initialization, never for live allocation.
        EXECUTE format('SELECT max((regexp_match(%I, $1))[1]::numeric) FROM %I', definition.column_name, definition.table_name)
            INTO highest USING definition.legacy_pattern;
        IF highest >= 9223372036854775807 THEN
            RAISE EXCEPTION 'Business numbering migration: numeric identifier exceeds supported counter range in %', definition.table_name;
        END IF;
        EXECUTE format('INSERT INTO business_number_sequences(organization_id, number_type, current_value) SELECT organization_id, $1, max((regexp_match(%I, $2))[1]::numeric)::bigint FROM %I WHERE %I ~ $2 GROUP BY organization_id',
            definition.column_name, definition.table_name, definition.column_name)
            USING definition.number_type, definition.legacy_pattern;
    END LOOP;
END $$;

-- Missing references only: deterministic per-type, organization, creation time and UUID ordering.
DO $$
DECLARE definition RECORD; document RECORD;
BEGIN
    FOR definition IN SELECT * FROM business_number_types ORDER BY number_type LOOP
        FOR document IN EXECUTE format('SELECT id, organization_id FROM %I WHERE nullif(btrim(%I), '''') IS NULL ORDER BY organization_id, %I, id', definition.table_name, definition.column_name,
                CASE WHEN definition.table_name = 'lots' THEN 'received_at' ELSE 'created_at' END) LOOP
            EXECUTE format('UPDATE %I SET %I = $1 WHERE id = $2', definition.table_name, definition.column_name)
                USING next_business_number(document.organization_id, definition.number_type), document.id;
        END LOOP;
        EXECUTE format('ALTER TABLE %I ALTER COLUMN %I SET NOT NULL', definition.table_name, definition.column_name);
        EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I UNIQUE (organization_id, %I)', definition.table_name,
            'uk_' || definition.table_name || '_organization_business_number', definition.column_name);
        EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I CHECK (btrim(%I) <> '''')', definition.table_name,
            'ck_' || definition.table_name || '_business_number_not_blank', definition.column_name);
    END LOOP;
END $$;

-- Previous lots were globally unique; the human-readable reference now belongs to its tenant.
ALTER TABLE lots DROP CONSTRAINT uk_lots_lot_number;

CREATE FUNCTION assign_and_protect_business_number() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE definition business_number_types%ROWTYPE; supplied TEXT; parsed NUMERIC;
BEGIN
    SELECT * INTO STRICT definition FROM business_number_types WHERE table_name = TG_TABLE_NAME;
    supplied := to_jsonb(NEW) ->> definition.column_name;
    IF TG_OP = 'UPDATE' THEN
        IF supplied IS DISTINCT FROM (to_jsonb(OLD) ->> definition.column_name)
           OR NEW.organization_id IS DISTINCT FROM OLD.organization_id THEN
            RAISE EXCEPTION 'Business reference and its organization are immutable' USING ERRCODE = '23514';
        END IF;
        RETURN NEW;
    END IF;
    IF nullif(btrim(supplied), '') IS NULL THEN
        supplied := next_business_number(NEW.organization_id, definition.number_type);
        NEW := jsonb_populate_record(NEW, jsonb_build_object(definition.column_name, supplied));
    ELSE
        -- Controlled legacy imports/fixtures retain their references and cannot leave the counter behind.
        -- Ordinary create DTOs do not bind these fields; application forms never supply them.
        parsed := (regexp_match(supplied, definition.legacy_pattern))[1]::numeric;
        IF parsed IS NOT NULL THEN
            IF parsed >= 9223372036854775807 THEN
                RAISE EXCEPTION 'Business reference exceeds supported counter range' USING ERRCODE = '23514';
            END IF;
            INSERT INTO business_number_sequences(organization_id, number_type, current_value)
            VALUES (NEW.organization_id, definition.number_type, parsed::bigint)
            ON CONFLICT (organization_id, number_type) DO UPDATE
              SET current_value = greatest(business_number_sequences.current_value, excluded.current_value), updated_at = clock_timestamp();
        END IF;
    END IF;
    RETURN NEW;
END $$;

DO $$
DECLARE definition RECORD;
BEGIN
    FOR definition IN SELECT * FROM business_number_types LOOP
        EXECUTE format('CREATE TRIGGER business_number_guard BEFORE INSERT OR UPDATE ON %I FOR EACH ROW EXECUTE FUNCTION assign_and_protect_business_number()', definition.table_name);
    END LOOP;
END $$;

CREATE FUNCTION protect_business_number_counter() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'Business number counters cannot be deleted' USING ERRCODE = '23514';
    END IF;
    IF NEW.organization_id IS DISTINCT FROM OLD.organization_id OR NEW.number_type IS DISTINCT FROM OLD.number_type
       OR NEW.current_value < OLD.current_value THEN
        RAISE EXCEPTION 'Business number counters cannot be reassigned or decreased' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER business_number_counter_guard BEFORE UPDATE OR DELETE ON business_number_sequences
    FOR EACH ROW EXECUTE FUNCTION protect_business_number_counter();

COMMENT ON TABLE business_number_types IS 'Stable operational prefixes; semantic SKU/login/tax codes and legal document numbering are outside this subsystem.';
COMMENT ON TABLE business_number_sequences IS 'Organization-wide atomic counters. Branches share the tenant counter. Never reset on cancellation/reversal.';
