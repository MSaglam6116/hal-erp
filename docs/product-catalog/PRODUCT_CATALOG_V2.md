# Product Catalog V2

Product remains the stable operational identity used by Goods Receipt, Inventory, FIFO, Sales, reporting, and onboarding. Category, variety, and grade are optional tenant-scoped reusable catalog options. Changing catalog presentation never rewrites completed documents, inventory movements, lots, allocations, or profitability provenance.

Product names are authoritative. The UI derives a display label from `name · variety · grade`; it never silently rewrites the name or code. Default unit changes remain blocked after any operational history exists.

Product images are optional JPEG, PNG, or WEBP files up to 2 MB. The database stores only generated-file metadata. Images are retrieved through tenant-authorized API access and are not part of historical transaction truth.

Future HKS integration must remain a separate adapter-owned mapping, conceptually `Product -> HksProductMapping`. Product Catalog V2 does not contain guessed HKS identifiers, credentials, tables, or workflows.

The catalog list and shared operational selector use paged server search. The selector requests at most 20 active products and is shared by Sales, Goods Receipt, Stock Transfer, and Stock Adjustment.
