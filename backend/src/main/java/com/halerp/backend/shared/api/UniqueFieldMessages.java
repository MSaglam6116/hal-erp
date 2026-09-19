package com.halerp.backend.shared.api;

import java.util.Locale;
import java.util.Map;

/** Maps database unique constraints to the field and the user-facing message shown on a duplicate. */
final class UniqueFieldMessages {
    record Entry(String field, String message) {}

    private static final Map<String, Entry> BY_CONSTRAINT = Map.ofEntries(
            Map.entry("uk_customers_org_national_id", new Entry("nationalId", "Bu T.C. Kimlik No ile kayıtlı bir müşteri zaten var.")),
            Map.entry("uk_customers_org_tax_number", new Entry("taxNumber", "Bu vergi numarası ile kayıtlı bir müşteri zaten var.")),
            Map.entry("uk_producers_org_national_id", new Entry("nationalId", "Bu T.C. Kimlik No ile kayıtlı bir müstahsil zaten var.")),
            Map.entry("uk_producers_org_tax_number", new Entry("taxNumber", "Bu vergi numarası ile kayıtlı bir müstahsil zaten var.")),
            Map.entry("uk_products_organization_code", new Entry("code", "Bu ürün kodu zaten kullanılıyor.")),
            Map.entry("uk_organizations_code", new Entry("code", "Bu organizasyon kodu zaten kullanılıyor.")),
            Map.entry("uk_branches_company_code", new Entry("code", "Bu şube kodu zaten kullanılıyor.")),
            Map.entry("uk_app_users_organization_username", new Entry("username", "Bu kullanıcı adı zaten kullanılıyor.")),
            Map.entry("uk_platform_users_username", new Entry("username", "Bu kullanıcı adı zaten kullanılıyor.")),
            Map.entry("uk_treasury_accounts_org_code", new Entry("code", "Bu hesap kodu zaten kullanılıyor.")),
            Map.entry("uk_charge_definitions_organization_code", new Entry("code", "Bu kural kodu zaten kullanılıyor.")),
            Map.entry("uk_goods_receipts_branch_number", new Entry("receiptNumber", "Bu mal kabul numarası zaten kullanılıyor.")),
            Map.entry("uk_sales_branch_number", new Entry("saleNumber", "Bu satış numarası zaten kullanılıyor.")));

    private UniqueFieldMessages() {}

    static Entry find(String constraint) {
        return constraint == null ? null : BY_CONSTRAINT.get(constraint.toLowerCase(Locale.ROOT));
    }
}
