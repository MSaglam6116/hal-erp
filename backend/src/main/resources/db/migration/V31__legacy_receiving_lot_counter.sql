-- Receiving originally emitted YYYY-BRANCH-NNNNNN without a LOT prefix.
-- Keep the already applied V30 and every assigned label unchanged; recognize that historical format too.
UPDATE business_number_types
SET legacy_pattern = '^(?:LOT-|(?:(?:LOT|ADJ|TRF|OPN)-)?[0-9]{4}-.+-)([0-9]+)$'
WHERE number_type = 'LOT';

DO $$
DECLARE pattern TEXT; highest NUMERIC;
BEGIN
    SELECT legacy_pattern INTO STRICT pattern FROM business_number_types WHERE number_type = 'LOT';
    SELECT max((regexp_match(lot_number, pattern))[1]::numeric) INTO highest FROM lots;
    IF highest >= 9223372036854775807 THEN
        RAISE EXCEPTION 'Business numbering migration: legacy lot identifier exceeds supported counter range';
    END IF;
    -- Migration-only initialization. Never lower an already committed V30 counter.
    INSERT INTO business_number_sequences(organization_id, number_type, current_value)
    SELECT organization_id, 'LOT', max((regexp_match(lot_number, pattern))[1]::numeric)::bigint
    FROM lots WHERE lot_number ~ pattern GROUP BY organization_id
    ON CONFLICT (organization_id, number_type) DO UPDATE
      SET current_value = greatest(business_number_sequences.current_value, excluded.current_value),
          updated_at = clock_timestamp();
END $$;
