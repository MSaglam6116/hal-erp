# Stage 2 workflow and contract traces

Snapshot: `develop`, `4c356e43d14e35093554b36e650d165703e24445`. This is an implementation trace, not runtime verification. Full-file versus partial/context coverage is recorded separately in [the ledger](coverage-checklist.csv). Links to routes/shared definitions refer to already-reviewed Stage 1 sources and earn no new coverage.

## Navigation, route, controller and service comparison

The main navigation's Tanımlar entry leads to `/app/definitions`. Definition landing cards and tabs expose these lists using the following roles. [App.tsx:120](../../desktop/src/renderer/App.tsx#L120) defines all the matching routes; [DefinitionsTabs.tsx:5](../../desktop/src/renderer/features/definitions/DefinitionsTabs.tsx#L5) and [DefinitionsLandingPage.tsx:7](../../desktop/src/renderer/features/definitions/DefinitionsLandingPage.tsx#L7) implement visibility. Current subscription/auth gates remain prior-stage context.

| Area | Desktop routes/components | UI visibility/mutations | Backend authorization | Service ownership |
| --- | --- | --- | --- | --- |
| Customer | `/app/definitions/customers`, `/new`, `/:customerId`, `/:customerId/edit`; PartyList/NewParty/PartyDetailWithNotes → PartyDetail/EditParty; nested CustomerRiskPanel | Read: ORG_ADMIN, MANAGER, SALES, CASHIER. Mutation controls: ORG_ADMIN/MANAGER | CustomerController uses the matching role sets plus organization/customer predicates on every route | create/edit/search require current organization; risk update checks locked customer owner. Detail/list/status rely on controller owner guard |
| Producer | Equivalent `/app/definitions/producers` routes; same kind-specific Party components | Read: ORG_ADMIN, MANAGER, RECEIVING, CASHIER. Mutations: ORG_ADMIN/MANAGER | ProducerController roles + organization/producer predicate | create/edit/search check current organization; detail/list/status rely on controller owner guard |
| Product | `/app/definitions/products`, `/new`, `/:productId`, `/:productId/edit`; ProductList/NewProduct/ProductDetail/EditProduct; official tab embeds OfficialCatalogPage | Read: ORG_ADMIN, MANAGER, SALES, RECEIVING. Mutations: ORG_ADMIN/MANAGER | Product/Media/Official controllers combine role and owner checks; option status controller delegates owner validation to service | ProductService, media and official configuration explicitly check owner; option service checks owner, and product option resolution uses validated parent Organization |
| Commercial rule | `/app/definitions/commercial-rules`, `/new`, `/:definitionId`, `/:definitionId/clone`; list/new/detail/clone components | Management: ORG_ADMIN/MANAGER. Preview/manual selection also appears in SALES/RECEIVING draft forms | Definition controller management roles + owner predicates; preview/selectable use matching transaction role and organization predicate | Status/clone/expiry/overlaps/preview explicitly check owner; create/list/detail rely on controller. Manual selection checks each ID owner |

OrganizationNotice explicitly says these definitions are organization-wide and branch selection does not change the list. Product/party/rule records have no company/branch applicability column in these reviewed domains. Global official product/variant metadata is deliberately shared; operational Product remains tenant-owned. Hidden controls are not the enforcement boundary. Tenant SUPER_ADMIN behavior is inherited from Stage 1 account-type guards, not a new bypass granted by these controllers.

## Customer and producer lifecycle

1. **Form/input:** PartyPages creates a type plus name/contact/optional identity/address fields, with business number display supplied by the shared readonly component. Edit exposes name, tax office, phone/email/address; type, identity and business number remain readonly. Active status is a separate action, with deactivation confirmation.
2. **Frontend validation:** `validateFields` applies required trimmed name and text/contact/identity format rules. Empty optional values become null. C3 identifies retained hidden identities; some optional field error props are also not passed through to Field, so a later validation-UX correction should ensure every validated key has visible feedback. The prior shared validators were consulted, not newly credited.
3. **Client/controller DTO:** definitionsApi posts/puts kind-specific request shapes. Create/UpdateCustomerRequest and producer equivalents define sizes, format annotations and SafeText. No owner UUID is bound from the body. ServerNumberedRequest rejects automatic-field names through its unknown-field handler. Update DTOs intentionally omit immutable type/identity fields.
4. **Service/domain:** create loads the requested organization and requires it match CurrentUser, trims optional strings and normalizes phone/email; generated business number is read after `saveAndFlush`, and CREATE is audited. Edit locks the party, checks owner, updates only editable fields, skips a no-op and audits changed fields. Status toggles preserve the row and its number, but rely on controller owner guards and lack a status audit call. Detail/list rely on the controller owner guard as recorded under Stage 1 R1.
5. **Queries/response/display:** CustomerRepository/ProducerRepository list and search by organization, active parameter and bounded search/limit, searching names/number/identity/contact and using stable ordering. Response DTOs return stable UUID/number/owner/type/contact/status/timestamps; customer response adds a bulk-resolved risk/default NORMAL result. Lists/details use those returned fields; search selections request `active=true`, limit 20, and selected-ID detail lookup preserves an existing draft reference. C2 incorrectly labels producers as risky.

Customer risk uses a unique customer profile, owner derived from customer and a trusted actor reference. CustomerRiskService locks/checks customer ownership before mutation; WARNING/BLOCKED needs a reason, start must not exceed end, and NORMAL clears reason/dates. Effective range is inclusive. `requireSaleAllowed` checks BLOCKED on Europe/Istanbul today **or** transaction saleDate; a future risk date can therefore reject a forward-dated sale even when today's returned effectiveStatus is NORMAL. UI warnings describe current effectiveStatus; server remains authoritative. C5 describes form-baseline defects, not a bypass of that gate.

**Operational caller context:** SaleService create/update locks customer, validates tenant owner/active and calls the risk gate; completion repeats them. GoodsReceiptService create/update/complete validates producer owner/active. Both validate product ownership/activity. These are partial method traces, not completed sales/receiving module review. Consignment form lookups were consulted at 75–163: its separate dropdowns filter fetched producer/product lists to active rows. Its remaining lifecycle/backend was not reviewed in this stage.

## Product/catalog/image lifecycle

1. ProductPages captures semantic code, name, optional category/variety/grade, default unit and optional image. Name/code are required on create; name is required on edit; local image size is checked. Options are offered through active-only datalists, but free text is allowed and backend resolution is authoritative. SKU is readonly on edit; the shared payload still includes it, without a bound backend mutation.
2. definitionsApi uses ProductController create/edit/status/search/list/detail and ProductMediaController image routes; productCatalogApi supplies operational search/detail/options and protected blob reads. DTOs constrain sizes/unit/required fields; grade's missing SafeText is the asymmetry recorded in the report.
3. ProductService requires the current Organization, uppercase-normalizes SKU, relies on organization/code uniqueness, cleans names, resolves catalog options under that Organization/type/folded name, and derives search text/display name. Option resolution rejects inactive matches and creates missing matches; SQL guarantees organization/type/normalized-name uniqueness. An inactive option retained by an unrelated edit remains a business-policy question.
4. Product edit/status lock the product and recheck owner. Unit changes call the explicit operational-history repository checks before mutation; presentations change without rewriting operational records. Returned DTO exposes optional option IDs/names, displayName, image URL/timestamp and official provenance. Code/officialVariantId have no edit path.
5. ProductSelector requests organization-scoped active search, page zero/size 20; it filters excluded IDs after paging and offers selected-product detail resolution. Receipt/SaleItemsEditor copies the selected default unit into the item and keeps decimal inputs as strings. Backend sale/receipt callers reject foreign/inactive products and unit mismatch on creation/completion. Stock adjustment/transfer selector call sites were consulted only; their backend workflows remain unreviewed. If excluded records fill the first result page, a blank-query selector can say no matching active product while later pages contain products; explicit search can still find them. This pagination UX limitation has not been treated as an authorization defect.
6. Product image upload is a separate request after successful create/update. New-product create catches an image failure, navigates to the persisted product and presents a warning; edit can persist text before a later image failure, displaying a request error and allowing retry. This split is visible source behavior, not transactional all-or-nothing image editing. The returned image URL is a protected API path with an update version, and ProductThumbnail uses authenticated blob fetches and object URL cleanup.
7. ProductMediaService rechecks tenant owner, bounds file size to 2 MB, requires matching JPEG/PNG/WEBP MIME/extension/signature, rejects path separators/traversal, and writes a UUID filename under the organization directory. Read uses only stored generated metadata and contained paths. Old-file deletion waits for successful transaction completion; rollback removes new files. Concurrent product/image writers remain S2-R1.

## Official reference products and variants

- OfficialProduct/OfficialProductVariant are global reference entities with source keys, parent hierarchy, exact source names, notification unit and page/row coordinates. Product's nullable immutable officialVariantId attaches the tenant's operational row/configuration; V32 enforces one per organization/variant. Tenant VARIETY options remain separate, without being mistaken for the source hierarchy.
- V33 seed source contains 170 products and 281 variants, with source spellings retained. The pinned-source documentation distinguishes those keys from HKS provider IDs. No external catalog/PDF refresh or independent legal accuracy certification was performed.
- V36/V37 and OfficialCatalogMaterializationService fill missing tenant links, map Kg → KG, Adet → PIECE, Bağ → BUNCH, resolve SKU collisions and preserve existing UUIDs and active/inactive state. The runtime materializer locks the organization and checks completeness; the previously reviewed platform provisioning call invokes it. Pilot provisioning was not separately reviewed here.
- OfficialCatalogService search checks organization owner, groups matching variants under full parent groups, applies tenant active filtering, searches source/local labels and pages groups. Global reference IDs in the request are intentional; any existing tenant link lookup is organization-scoped.
- Configure checks owner, locks organization, validates master activity when activating, finds its linked Product and uses ordinary product status logic, or creates its missing link with collision handling. OfficialCatalogPage supports search/filter/page/toggle and refreshes its revision after mutation; groups link to the ordinary product card. Obsolete search responses are rejected.

## Business-number allocation

The frontend never allocates/reserves customer or producer numbers. Requests implement ServerNumberedRequest; entities mark `businessNumber` insert-generated and not updatable. V30 registers document types and defines one atomic allocator: `(organization_id, number_type)` insert/upsert increments and returns current value, with minimum six-digit padding that never truncates a longer number.

Insert triggers assign a missing reference; controlled supplied legacy labels are retained and advance parseable counters. Update triggers forbid changes to document reference or owner. Organization/reference unique constraints include all statuses; counter guards forbid delete/decrease/reassignment. Migration initialization is the only max-based path, checks duplicates before adding uniqueness, and fills only missing references. V31 expands legacy lot recognition and only raises counters. Allocation participates in the document transaction; no gapless/legal-number promise was found.

V51 registers TREASURY_ACCOUNT/KSA in the same subsystem and explicitly documents supplied code acceptance; its account application paths are outside Stage 2. Thus the old identifier document's ten-type/no ordinary legacy-input description is not generalized to every current registry entry. Product/rule codes remain semantic in these Stage 2 modules.

BusinessReferenceRepository returns labels for trusted UUID provenance, scopes each union branch to organization, deduplicates IDs and executes chunks of at most 100. It does not replace UUID identities with human-readable numbers or expose a raw endpoint.

## Commercial rule lifecycle and preview/application parity

Creation form passes decimal rate/amount strings with explicit transaction/effect/auto mode, type-derived base and dates. Backend DTO/service validation enforces positive exactly-one rate/fixed amount, appropriate precision, SALE↔SALE_SUBTOTAL or GOODS_RECEIPT↔PURCHASE_SUBTOTAL, required applicability and inclusive valid date order. Rule code is normalized/organization-unique. Mutation of financial terms is absent intentionally; clone creates a separate UUID/code/name/dates/status with unchanged terms, while existing active/effective-to actions remain mutable and audited.

Overlap query compares organization, transaction, charge type, effect, base, application mode and intersecting inclusive dates against other active rules. The UI explicitly says they can apply together. Automatic resolution selects **all** active effective automatic rules ordered by code/ID; manual selections add distinct validated IDs. No rule winner, branch override or rate compounding is intended by the inspected source.

| Boundary | Preview | Operational path inspected |
| --- | --- | --- |
| Input base | CommercialRulePreviewRequest BigDecimal with two fraction digits and one-billion max | Sale/receipt subtotal is sum of quantity × unit-price/cost, each HALF_UP to two places; operational precision allows 17 integer digits |
| Automatic rules | CommercialRuleResolver.resolveForPreview → resolveAutomatic → scoped effective repository query | resolveForCompletion → same resolveAutomatic/query |
| Manual rules | ManualCommercialRuleService.validateForDraft → shared validate/invalidReason | validateForCompletion → pessimistic-read requested definitions → same validate/invalidReason |
| Per-rule amount | CommercialChargeCalculationService.calculate | Same service/method; immutable SaleCharge/GoodsReceiptCharge constructor copies result and validates tenant/type/base |
| Aggregation | Signed money sums of automatic/manual; base + adjustment returned at scale two | Same rounded signed amount sums; final total additionally checked by money for nonnegative/domain precision |
| Presentation/history | Information-only matching rules, amounts and projected totals | Snapshot rows saved at completion; later status/end changes do not alter stored terms/amounts |

SaleForm/GoodsReceiptForm request selectable manual rules for transaction date, preserve already-selected invalid rules for visible removal, and call the preview endpoint with shared documentMath subtotal and selected IDs. C4 is the invalid chip-add gate; C7 is the input ceiling. They do not reimplement percentage/fixed rule arithmetic in TypeScript. Displayed estimates can become stale until a changed input triggers another preview, and completion always reevaluates eligible rules.

## Endpoint-to-desktop associations used in this stage

`O` below means `/api/organizations/{organizationId}`; `id` means the corresponding entity UUID. These associations extend the Stage 0 record with source-inspected workflow behavior; the original inventory was not regenerated.

| Controller / HTTP path | Desktop caller/surface |
| --- | --- |
| Customer POST/GET `O/customers` | definitionsApi.createCustomer/listCustomers → NewParty/PartyList; legacy sales listCustomers helper |
| Customer GET `O/customers/search` | PartySelector.search customer (`active=true`, limit 20) |
| Customer GET/PUT `/api/customers/{id}` | definitionsApi.getCustomer/updateCustomer → detail/edit; PartySelector.get selected ID |
| Customer PATCH `/api/customers/{id}/active` | definitionsApi.setCustomerActive → PartyDetail |
| Customer PUT `/api/customers/{id}/risk` | definitionsApi.updateCustomerRisk → CustomerRiskPanel |
| Producer POST/GET `O/producers` | definitionsApi.createProducer/listProducers → NewParty/PartyList; receivingApi.listProducers in operational dropdown support |
| Producer GET `O/producers/search` | PartySelector.search producer (`active=true`, limit 20) |
| Producer GET/PUT `/api/producers/{id}` | definitionsApi.getProducer/updateProducer → detail/edit; PartySelector.get selected ID |
| Producer PATCH `/api/producers/{id}/active` | definitionsApi.setProducerActive → PartyDetail |
| Product POST/GET `O/products` | definitionsApi.createProduct/listProducts; salesApi/receivingApi legacy product-list helpers |
| Product GET `O/products/search` | definitionsApi.searchProducts → organization product list; productCatalogApi.search → shared ProductSelector |
| Product GET/PUT `/api/products/{id}` | definitionsApi.getProduct/updateProduct → detail/edit; productCatalogApi.get → selected product resolution |
| Product PATCH `/api/products/{id}/active` | definitionsApi.setProductActive → ProductDetail |
| Product catalog GET `O/product-catalog-options` | definitionsApi.listProductOptions/productCatalogApi.options → filters/datalists, first 100 options |
| Product catalog POST `O/product-catalog-options` | No explicit desktop wrapper/surface found; product edits can implicitly create options through resolve |
| Product catalog PATCH `/api/product-catalog-options/{id}/active` | No dedicated desktop management path found |
| Media GET `/api/products/{id}/image` | ProductThumbnail → productCatalogApi image blob helper, using generated imageUrl |
| Media PUT/DELETE `/api/products/{id}/image` | definitionsApi image upload/remove → product create/edit |
| Official GET `O/official-products` | productCatalogApi.official → OfficialCatalogPage/groups |
| Official PUT `O/official-products/variants/{variantId}/configuration` | productCatalogApi.configureOfficial → official active/passive action |
| Commercial POST/GET `O/commercial-charge-definitions` | definitionsApi.createRule/listRules → new/list |
| Commercial GET `/api/commercial-charge-definitions/{id}` | definitionsApi.getRule → detail/clone |
| Commercial PATCH `/api/commercial-charge-definitions/{id}/active` | definitionsApi.setRuleActive → detail |
| Commercial POST `/api/commercial-charge-definitions/{id}/clone` | definitionsApi.cloneRule → clone page |
| Commercial PATCH `/api/commercial-charge-definitions/{id}/effective-to` | definitionsApi.expireRule → detail expiry form |
| Commercial GET `/api/commercial-charge-definitions/{id}/overlaps` | definitionsApi.ruleOverlaps → detail links/warning |
| Commercial POST `O/commercial-charge-definitions/preview` | definitionsApi.previewRules → management preview; salesApi/receivingApi.previewRules → draft forms |
| Commercial GET `O/commercial-charge-definitions/selectable` | salesApi/receivingApi.selectableManualRules → draft manual chips |

Businessnumber has no controller endpoint. None was invented for allocation or reference resolution. The other callers already catalogued in Stage 0, such as current-account, import, report and financial surfaces, remain candidates for their own stages and receive no new inspection credit from this association table.
