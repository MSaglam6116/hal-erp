# Official default product catalog — Phase 1

## Existing architecture and selected model

The existing `product` module owns tenant-scoped `products`, unique by organization/code. Goods receipt items, lots, inventory ledger movements, FIFO allocations, sales, reports and onboarding imports retain foreign keys to these products. V26 adds tenant-scoped reusable CATEGORY/VARIETY/GRADE options, normalized search and optional protected product images. Product unit changes are blocked after operational history. Both platform and pilot provisioning previously created organizations without operational products. The unrelated `platform_products` table describes subscriptions and was not reused or changed.

The official hierarchy lives once in `official_products` and `official_product_variants`, inside the existing product module. Existing reusable variety options cannot express a shared, source-owned MAL ADI → MALIN CİNSİ identity: they belong to a tenant and do not have a parent product. Two reference tables therefore supplement the existing operational model.

`products.official_variant_id` is an optional, immutable link to a master variant. The existing product row is also the organization's configuration (active state, local name/classification, commercial unit, image). An organization has at most one linked product per official variant. No new operational product system or organization configuration table is introduced.

All existing and new organizations read the shared catalog through the organization-authorized API. Phase 2 makes every official variant operationally available by default: V36/V37 backfill missing tenant Product rows, while platform and pilot provisioning invoke the same materializer for new organizations. Existing linked active/passive rows and UUIDs are preserved; only missing links are created as active. Tenant admins normally choose **Pasife Al** for products they do not use, and later activation/deactivation reuses the same UUID. Ordinary active-product selectors therefore find default official products in receiving, sales, adjustments and transfers without hundreds of manual activation actions.

## Official source, extraction and counts

Source: [Ministry/HKS Tebliğ appendix](https://www.hal.gov.tr/Teblig/Toptanc%C4%B1%20Halinde%20veya%20Hale%20Bildirilerek%20%C4%B0%C5%9Flem%20G%C3%B6recek%20Mallar%20Hakk%C4%B1nda%20Tebli%C4%9F_Ek.pdf), retrieved 2026-09-09. The query website and SOAP service are not runtime dependencies; no SOAP client was implemented.

- **170** distinct MAL ADI products.
- **281** MALIN CİNSİ rows, including every single-cins product.
- **3** notification units: **Kg: 252 rows; Adet: 16; Bağ: 13**.
- Page row counts: **38, 41, 39, 43, 41, 47, 32**.
- Original PDF SHA-256: `2d7b56f48f584569b86e91ba98f4d6230ea97ddfcd7ed7b886704d0b7f568afb`.

Artifacts are in `docs/product-catalog/official/`: original PDF, complete UTF-8 CSV, and source/count manifest. `scripts/extract-official-catalog.py` uses development-only PyMuPDF 1.28.2 table boundaries, propagates merged MAL ADI cells only within each page, removes table headings, and normalizes layout whitespace. All seven rendered pages were visually inspected against extracted cells. Source spellings and distinct product records are retained, including AVOKADO/AVAKADO, ELMA STARKING/STARKİNG, MAYDONOZ, ÜZÜM,BEYAZ and separate pepper products. DOMATES has exactly nine variants; DOMATES, SALÇALIK remains separate.

The offline extractor verifies the PDF checksum and per-page counts, rejects unreviewed revisions, and writes CSV, metadata and SQL to an explicit output directory. Example, with the development tool installed:

```text
python scripts/extract-official-catalog.py docs/product-catalog/official/teblig-appendix.pdf .tmp-catalog-review
```

Compare generated artifacts before making a **new** migration; never replace an applied migration. The application does not import Python or download/parse the PDF.

## Migrations, identity and collision handling

- **V32__official_product_catalog.sql** creates the two master tables, the nullable product FK and `(organization_id, official_variant_id)` uniqueness; extends existing commercial-unit checks with BUNCH.
- **V33__seed_official_teblig_catalog.sql** inserts all 170/281 records. It is generated from the pinned PDF and uses `ON CONFLICT (source_key) DO NOTHING`.
- **V36__official_catalog_default_active.sql** materializes missing official Product links for organizations while preserving existing custom and linked rows.
- **V37__complete_official_catalog_materialization.sql** retries collisions without a fixed suffix ceiling and enforces complete materialization.
- No old migration is modified. Hibernate remains `ddl-auto=validate`.

Master source is `HKS_TEBLIG`. Keys such as `HKS_TEBLIG:P034:V002` identify frozen product/variant occurrences in this reviewed appendix. UUIDs are deterministic MD5-derived UUID values of those keys. These are **HAL ERP source identities**, not HKS service IDs or codes. Once released, keys/UUIDs stay fixed across spelling corrections or future source revisions; a new PDF must be reviewed and mapped instead of regenerating existing identities by its row order.

Custom products have a null official link and API source `CUSTOM`. Migration never deletes, overwrites or matches them by name. Existing IDs, images, classifications, activation state and document relationships remain intact. Creating/importing custom products continues through existing APIs and import code.

Materialized official tenant codes start `TBL-Pxxx-Vxxx`; an occupied code receives the first free numeric suffix (`-1`, `-2`, ...). Name collisions are legal and never merge records. Organization row locking, insertion retries and a postcondition protect complete materialization; a database unique constraint prevents multiple linked products. Repeated materialization and activation are idempotent. Audit CREATE/ACTIVATE/DEACTIVATE events retain organization scope and use the existing safe metadata fields.

## Units and future HKS linkage

Official notification text remains on the master variant, separately from `Product.defaultUnit`. The initial operational mapping is Kg → KG, Adet → PIECE, Bağ → BUNCH. Existing BAG continues to mean Çuval. No existing quantities or units are converted. The tenant may choose another commercial unit before operational history; its notification unit remains unchanged. This phase does not calculate notification quantities or unit conversion ratios.

No speculative `hksProductId`, `hksVariantId` or `hksProductCode` fields/values were added. Future adapter-owned mappings should link actual UrunId to `official_products.id`, and actual cins IDs/UrunKodu to `official_product_variants.id`; nullable provider fields can be added there or in dedicated mapping tables when the service contract and values are available. Sync can enrich these master identities while all organization configurations and operational UUIDs remain stable. Production methods, quantity units, goods qualifications, notifications, künye, rüsum and e-documents are outside this phase.

## API and desktop

Organization-scoped reads: `GET /api/organizations/{organizationId}/official-products?query=domates&active=true&page=0&size=20`. Query searches official names, cins and configured local names using Turkish-aware folding. Pagination keeps complete matching product groups together; a cins search returns matching cins within their official parent. Blank active filter includes all source entries; false includes explicitly inactive tenant products. Missing tenant links are treated as an integrity condition and are completed by migration/provisioning materialization.

Admin configuration: `PUT /api/organizations/{organizationId}/official-products/variants/{variantId}/configuration`, body `{"active":true}`. ORG_ADMIN/MANAGER may mutate; SALES/RECEIVING may read. Controller authorization and service organization checks both apply. Existing product APIs retain their tenant checks. Official metadata is returned separately on ProductResponse and remains searchable after a local name change.

Tanımlar → Ürünler opens **Resmi Katalog** by default. It has product/cins search, status filter, pagination and expandable MAL ADI groups. Results show exact cins, notification units, official origin, tenant active/passive state and deactivation/reactivation actions. Linked entries lead to the ordinary product card. **İşletme Ürünleri** preserves existing product filters/cards/images and clearly marks official versus custom products. Product details show official identity and notification unit separately from commercial unit. No internal UUID is displayed to the user.

Manual acceptance: start normally so Flyway applies V36/V37, log in as TESTHAL01 ORG_ADMIN, open Tanımlar → Ürünler, confirm official cins are active, deactivate/reactivate one cins, then select it in Mal Kabul and Satış. The same tenant Product UUID is reused and no per-product manual bootstrap is required.

## Verification

New backend tests compare every persisted master tuple to the reviewed CSV (including hierarchy, UUIDs, spelling, units and source coordinates); exercise clean migration, V31 upgrade and repeated seed/migrate; verify real provisioning and existing-organization visibility, HTTP/service tenant isolation, non-destructive name/code collision handling, idempotent activation, customization and preserved source search; and complete two receipts → two lots → FIFO sale for KG, PIECE and BUNCH, including the unit-history guard.

Desktop tests execute the actual TSX group renderer with React and the existing build transformer, exercise action callbacks, verify expanded search/cins rendering and empty states, check active/passive/unused/readonly/busy behavior, preserve Turkish units, and verify organization-scoped search/configuration request payloads. Existing document arithmetic, platform/navigation and business-numbering regressions also run. No application dependency was added.

Exact final results, commands, remaining limitations and the full file inventory are recorded below after verification completes.
