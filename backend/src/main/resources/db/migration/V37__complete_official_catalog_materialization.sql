LOCK TABLE products IN SHARE ROW EXCLUSIVE MODE;

DO $$
DECLARE
    organization_record RECORD;
    variant_record RECORD;
    suffix BIGINT;
    candidate_code VARCHAR(100);
BEGIN
    FOR organization_record IN SELECT id FROM organizations ORDER BY id LOOP
        PERFORM id FROM organizations WHERE id = organization_record.id FOR UPDATE;
        FOR variant_record IN
            SELECT v.id, v.source_key, v.notification_unit,
                   replace(replace(v.source_key, 'HKS_TEBLIG:', 'TBL-'), ':', '-') AS base_code,
                   CASE WHEN p.name = v.name THEN v.name ELSE p.name || ' · ' || v.name END AS display_name
            FROM official_product_variants v
            JOIN official_products p ON p.id = v.product_id
            WHERE p.active = TRUE AND v.active = TRUE
              AND NOT EXISTS (
                  SELECT 1 FROM products existing
                  WHERE existing.organization_id = organization_record.id AND existing.official_variant_id = v.id
              )
            ORDER BY v.source_key
        LOOP
            suffix := 0;
            LOOP
                candidate_code := variant_record.base_code || CASE WHEN suffix = 0 THEN '' ELSE '-' || suffix END;
                INSERT INTO products(id, organization_id, code, name, default_unit, active, search_text,
                                     official_variant_id, created_at, updated_at)
                VALUES(gen_random_uuid(), organization_record.id, candidate_code, variant_record.display_name,
                       CASE variant_record.notification_unit WHEN 'Kg' THEN 'KG' WHEN 'Adet' THEN 'PIECE' WHEN 'Bağ' THEN 'BUNCH' END,
                       TRUE, left(translate(upper(candidate_code || ' ' || variant_record.display_name), 'ÇĞİÖŞÜ', 'CGIOSU'), 500),
                       variant_record.id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT DO NOTHING;
                EXIT WHEN FOUND OR EXISTS (
                    SELECT 1 FROM products linked
                    WHERE linked.organization_id = organization_record.id AND linked.official_variant_id = variant_record.id
                );
                suffix := suffix + 1;
            END LOOP;
        END LOOP;
    END LOOP;

    IF EXISTS (
        SELECT 1 FROM organizations o
        CROSS JOIN official_product_variants v
        JOIN official_products p ON p.id = v.product_id
        WHERE p.active = TRUE AND v.active = TRUE
          AND NOT EXISTS (
              SELECT 1 FROM products linked
              WHERE linked.organization_id = o.id AND linked.official_variant_id = v.id
          )
    ) THEN
        RAISE EXCEPTION 'Official catalog materialization is incomplete';
    END IF;
END $$;
