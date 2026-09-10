package com.halerp.backend.product.application;

import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class OfficialCatalogMaterializationService {
    private final JdbcTemplate jdbc;
    private final OrganizationRepository organizations;

    public OfficialCatalogMaterializationService(JdbcTemplate jdbc, OrganizationRepository organizations) {
        this.jdbc = jdbc; this.organizations = organizations;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public int materialize(UUID organizationId) {
        organizations.findByIdForUpdate(organizationId).orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        int inserted = jdbc.update("""
                INSERT INTO products(id, organization_id, code, name, default_unit, active, search_text,
                                     official_variant_id, created_at, updated_at)
                SELECT gen_random_uuid(), ?,
                       replace(replace(v.source_key, 'HKS_TEBLIG:', 'TBL-'), ':', '-'),
                       CASE WHEN p.name = v.name THEN v.name ELSE p.name || ' · ' || v.name END,
                       CASE v.notification_unit WHEN 'Kg' THEN 'KG' WHEN 'Adet' THEN 'PIECE' WHEN 'Bağ' THEN 'BUNCH' END,
                       TRUE,
                       left(translate(upper(replace(replace(v.source_key, 'HKS_TEBLIG:', 'TBL-'), ':', '-') || ' '
                           || CASE WHEN p.name = v.name THEN v.name ELSE p.name || ' · ' || v.name END), 'ÇĞİÖŞÜ', 'CGIOSU'), 500),
                       v.id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM official_product_variants v JOIN official_products p ON p.id = v.product_id
                WHERE p.active = TRUE AND v.active = TRUE
                  AND NOT EXISTS (SELECT 1 FROM products existing WHERE existing.organization_id = ? AND existing.official_variant_id = v.id)
                ON CONFLICT DO NOTHING
                """, organizationId, organizationId);
        List<MissingVariant> collisions = jdbc.query("""
                SELECT v.id, v.source_key, v.notification_unit,
                       CASE WHEN p.name = v.name THEN v.name ELSE p.name || ' · ' || v.name END AS display_name
                FROM official_product_variants v JOIN official_products p ON p.id = v.product_id
                WHERE p.active = TRUE AND v.active = TRUE
                  AND NOT EXISTS (SELECT 1 FROM products existing WHERE existing.organization_id = ? AND existing.official_variant_id = v.id)
                ORDER BY v.source_key
                """, (row, index) -> new MissingVariant(row.getObject("id", UUID.class), row.getString("source_key"),
                row.getString("display_name"), row.getString("notification_unit")), organizationId);
        for (MissingVariant variant : collisions) inserted += insertCollision(organizationId, variant);
        Integer missing = jdbc.queryForObject("""
                SELECT count(*) FROM official_product_variants v JOIN official_products p ON p.id = v.product_id
                WHERE p.active = TRUE AND v.active = TRUE
                  AND NOT EXISTS (SELECT 1 FROM products existing WHERE existing.organization_id = ? AND existing.official_variant_id = v.id)
                """, Integer.class, organizationId);
        if (missing == null || missing != 0) throw new IllegalStateException("Resmi katalog eksiksiz oluşturulamadı.");
        return inserted;
    }

    private int insertCollision(UUID organizationId, MissingVariant variant) {
        String baseCode = variant.sourceKey().replace("HKS_TEBLIG:", "TBL-").replace(':', '-');
        for (long suffix = 1; suffix < Long.MAX_VALUE; suffix++) {
            String code = baseCode + "-" + suffix;
            int inserted = jdbc.update("""
                    INSERT INTO products(id, organization_id, code, name, default_unit, active, search_text,
                                         official_variant_id, created_at, updated_at)
                    VALUES(?,?,?,?,?,?,?, ?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    ON CONFLICT DO NOTHING
                    """, UUID.randomUUID(), organizationId, code, variant.displayName(), unit(variant.notificationUnit()).name(),
                    true, ProductTextNormalizer.search(code, variant.displayName()), variant.id());
            if (inserted == 1) return 1;
            if (jdbc.queryForObject("select count(*) from products where organization_id=? and official_variant_id=?",
                    Integer.class, organizationId, variant.id()) == 1) return 0;
        }
        throw new IllegalStateException("Resmi ürün için boş ürün kodu bulunamadı.");
    }

    private static UnitOfMeasure unit(String notificationUnit) {
        return switch (notificationUnit) {
            case "Kg" -> UnitOfMeasure.KG;
            case "Adet" -> UnitOfMeasure.PIECE;
            case "Bağ" -> UnitOfMeasure.BUNCH;
            default -> throw new IllegalArgumentException("Desteklenmeyen bildirim birimi: " + notificationUnit);
        };
    }

    private record MissingVariant(UUID id, String sourceKey, String displayName, String notificationUnit) {}
}
