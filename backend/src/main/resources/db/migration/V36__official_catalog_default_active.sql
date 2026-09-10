WITH missing AS (
    SELECT o.id AS organization_id, v.id AS variant_id, v.notification_unit,
           replace(replace(v.source_key, 'HKS_TEBLIG:', 'TBL-'), ':', '-') AS base_code,
           CASE WHEN p.name = v.name THEN v.name ELSE p.name || ' · ' || v.name END AS display_name
    FROM organizations o
    CROSS JOIN official_product_variants v
    JOIN official_products p ON p.id = v.product_id
    WHERE p.active = TRUE AND v.active = TRUE
      AND NOT EXISTS (
          SELECT 1 FROM products existing
          WHERE existing.organization_id = o.id AND existing.official_variant_id = v.id
      )
), resolved AS (
    SELECT missing.*, candidate.code
    FROM missing
    CROSS JOIN LATERAL (
        SELECT missing.base_code || CASE WHEN suffix.value = 0 THEN '' ELSE '-' || suffix.value END AS code
        FROM generate_series(0, 9999) AS suffix(value)
        WHERE NOT EXISTS (
            SELECT 1 FROM products occupied
            WHERE occupied.organization_id = missing.organization_id
              AND occupied.code = missing.base_code || CASE WHEN suffix.value = 0 THEN '' ELSE '-' || suffix.value END
        )
        ORDER BY suffix.value
        LIMIT 1
    ) candidate
)
INSERT INTO products(id, organization_id, code, name, default_unit, active, search_text,
                     official_variant_id, created_at, updated_at)
SELECT gen_random_uuid(), organization_id, code, display_name,
       CASE notification_unit WHEN 'Kg' THEN 'KG' WHEN 'Adet' THEN 'PIECE' WHEN 'Bağ' THEN 'BUNCH' END,
       TRUE,
       left(translate(upper(code || ' ' || display_name), 'ÇĞİÖŞÜ', 'CGIOSU'), 500),
       variant_id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM resolved
ON CONFLICT (organization_id, official_variant_id) DO NOTHING;
