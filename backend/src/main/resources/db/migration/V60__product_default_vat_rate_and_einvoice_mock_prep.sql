-- Product.defaultVatRate: percentage (e.g. 1.00, 10.00, 20.00) used as the default when generating
-- an e-document for a Sale line. UBL-TR tax rates are integers at the whole-percent level, so a
-- NUMERIC(5,2) comfortably covers the 0-100 range with the two-decimal places TR tax tables use.
-- 20.00 reflects TR's current standard rate; existing rows are backfilled to that so historical sales
-- keep their effective rate when preview is generated against them.
ALTER TABLE products ADD COLUMN default_vat_rate NUMERIC(5,2) NOT NULL DEFAULT 20.00;
ALTER TABLE products ADD CONSTRAINT ck_products_default_vat_rate
    CHECK (default_vat_rate >= 0 AND default_vat_rate <= 100);

COMMENT ON COLUMN products.default_vat_rate IS
    'Default KDV rate (percentage) applied when generating an e-document for this product.';
