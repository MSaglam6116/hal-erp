-- Cash/bank account codes are numbered by the server like every other business reference (KSA-000001).
-- A code supplied explicitly (API clients, imports) is still accepted and keeps the counter ahead of it.
INSERT INTO business_number_types(number_type, table_name, column_name, prefix, legacy_pattern)
VALUES ('TREASURY_ACCOUNT', 'treasury_accounts', 'code', 'KSA', '^KSA-([0-9]+)$');

-- Codes already in that shape keep their place: the counter starts after the highest one per organization.
INSERT INTO business_number_sequences(organization_id, number_type, current_value)
SELECT organization_id, 'TREASURY_ACCOUNT', max((regexp_match(code, '^KSA-([0-9]+)$'))[1]::numeric)::bigint
FROM treasury_accounts WHERE code ~ '^KSA-([0-9]+)$' GROUP BY organization_id;

CREATE TRIGGER business_number_guard BEFORE INSERT OR UPDATE ON treasury_accounts
    FOR EACH ROW EXECUTE FUNCTION assign_and_protect_business_number();
