# HKS Regulatory and Policy Assumption Register

## 1. Purpose

This register contains claims that cannot be proven from the current HAL ERP repository or the three HKS WSDLs reviewed in Phase 0. They must not silently become production rules.

Labels used below:

- **UNKNOWN** — neither source establishes the fact.
- **REQUIRES OFFICIAL CONFIRMATION** — implementation or rollout depends on an authoritative HKS, ministry, legal, accounting or contractual answer.
- **DEFERRED** — a choice can safely wait for a later phase without inventing a rule now.

“Official confirmation” means an authoritative current HKS contract/policy, competent ministry guidance, or reviewed legal/accounting interpretation as appropriate. A historical PDF, blog, sample integration or remembered implementation is not sufficient when it conflicts with the current WSDL.

## 2. Contract provenance and service operation assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| The WSDL copies intended to accompany this task are byte-identical to the three WSDLs retrieved from the current official HTTPS endpoints on 2026-09-20. | **UNKNOWN.** No task-supplied WSDL files were present in the workspace or expected local locations, so their hashes could not be compared. | Generated bindings or documented fields could target a different revision. | Yes; compare SHA-256 and semantic diff before bindings are frozen. | 1/2 |
| The replacement HTTPS endpoints are the correct TEST and/or PRODUCTION endpoints for every account. | **UNKNOWN.** WSDL service addresses show an endpoint, but do not label environment or account eligibility. | Calls could reach the wrong environment or fail operational policy. | Yes. | 2 |
| SOAPAction values containing the historical namespace and double slash must be sent exactly as declared. | WSDL proves the declared value; server tolerance for variants is **UNKNOWN**. | Requests could be rejected despite correct payloads. | Confirm through non-mutating contract test; retain exact declared value. | 2 |
| All WSDL fields with `minOccurs=0` are optional in a valid business request. | **UNKNOWN.** Schema optionality does not establish business validation. | Writes may fail or, worse, be accepted with unintended meaning. | Yes, field-by-field before Phase 4. | 2/4 |
| An empty request DTO is accepted for every no-filter lookup. | **UNKNOWN.** The DTO is structurally empty, but credential/account prerequisites and server policies are not defined. | Initial sync/health checks could fail. | Confirm read-only. | 2 |
| `HataKodlari`, result `HataKodu`, `Mesaj`, HTTP status and SOAP Fault have a known precedence and success-code catalogue. | **UNKNOWN.** The WSDL describes shape only. | False success, false retry or hidden partial failure. | Yes; capture read-only examples and obtain official error catalogue. | 2/4 |
| A successful HTTP 200 means a successful HKS business operation. | **NOT PROVEN and must not be assumed.** Envelope/item errors may coexist with HTTP success. | Local state could be marked confirmed incorrectly. | Yes. | 2/4 |
| List response order matches `BildirimKaydet` request order. | **UNKNOWN.** No correlation/ordering rule is declared. | Batch results could attach to the wrong local command. | Yes; default to one logical item per call until confirmed. | 4 |
| `BildirimKaydet` is batch-atomic. | **UNKNOWN.** The array contract has no transaction semantics. | A retry could duplicate successful items after partial failure. | Yes. | 4 |
| Maximum batch size, response size, query window and throttling limits are known. | **UNKNOWN.** No policy/facets/pagination are exposed. | Timeouts, service rejection or excessive memory/PII retrieval. | Yes. | 2/4/6 |
| Every operation classified READ/REFERENCE has no business mutation. | The name and contract expose only query-like results, but server-side policy effects are **UNKNOWN**. | A supposedly harmless production test could have an unexpected policy effect. | Confirm the approved read-only test list with HKS/account owner. | 2 |
| There are no current HKS operations beyond the 24 in the supplied/current WSDL set that HAL must use for correction, cancellation or reconciliation. | **UNKNOWN.** These WSDLs expose no cancel/reverse operation, but absence does not prove no separate service/process exists. | Local reversal could remain inconsistent with HKS. | Yes before Phase 4 cancellation behavior. | 4/5 |

## 3. Authentication, account and HKS policy assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| `UserName`, `Password` and `ServicePassword` are all mandatory on every successful call. | **UNKNOWN.** They occur in every body wrapper but are schema-optional. | Incorrect validation or failed calls. | Confirm with non-mutating calls/account documentation. | 2 |
| `ServicePassword` has the same lifecycle and owner as `Password`. | **UNKNOWN.** No semantics or rotation rules are in WSDL. | Rotation or incident recovery could break access. | Yes. | 1/2 |
| Credentials identify one organization, company, branch, workplace or legal person in a predictable way. | **UNKNOWN.** Authorization scope is not declared. | Cross-company/branch records may be queried or submitted under the wrong identity. | Yes before mapping activation. | 2 |
| One HKS account may legally and technically be used simultaneously by multiple HAL ERP workers or other software products. | **REQUIRES OFFICIAL CONFIRMATION.** The WSDL has no session/locking evidence and cannot establish usage policy. | Lockout, duplicate work, contract violation or inconsistent results. | Yes before concurrency/load rollout. | 2/6 |
| Calls are stateless merely because no token/session operation appears. | **UNKNOWN.** The WSDL exposes no application session, but server-side account throttling/affinity is not described. | Unsafe worker concurrency or connection assumptions. | Yes/operational verification. | 2/6 |
| TEST and PRODUCTION use separate credentials, data and endpoints. | **UNKNOWN.** This is a recommended account model, not a WSDL fact. | Test calls could affect production or credentials could be mixed. | Yes before account configuration. | 1/2 |
| HKS authorizes all 24 operations equally for a valid credential. | **UNKNOWN.** Per-operation authorization is not described. | Health could pass while required reads/writes fail. | Confirm per account and operation class. | 2/4 |
| Broad searches and repeated reference synchronization comply with HKS usage limits. | **UNKNOWN.** Rate limits and acceptable-use rules are absent. | Account throttling or policy breach. | Yes before scheduled sync. | 2 |
| Account access logs or query operations have no legal/audit consequence. | **UNKNOWN.** Not represented in WSDL. | Read-only testing might still be regulated/audited. | Confirm test protocol. | 2 |

## 4. Field semantics, identifiers and time assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| `UniqueId` is a UUID, globally unique, HKS-generated, caller-generated, or an idempotency key. | **UNKNOWN.** It is only `xsd:string`, optional in request and returned/queried elsewhere. | Duplicate prevention and reconciliation could be incorrect. | Yes before writes; treat as opaque correlation meanwhile. | 2/4 |
| `IslemKodu` is a durable transaction/correlation ID. | **UNKNOWN.** Only the name and string type are exposed. | Support/reconciliation might rely on a non-unique status code. | Yes; retain as opaque evidence. | 2/4 |
| Künye numbers are always positive, never use leading zero, never exceed signed 64-bit, and are globally unique forever. | Only current wire type `xsd:long` is proven; scope/lifecycle rules are **UNKNOWN**. | Identity collisions or rejected future formats. | Yes; persist canonical text and scope with organization/account. | 2/3 |
| TCKN/VKN fields accept both person and company identifiers wherever their names imply one or the other. | **UNKNOWN.** WSDL has strings with inconsistent field names and no pattern facets. | Party queries/mappings may reject valid entities or merge identities. | Yes, per operation. | 2/3/4 |
| `DogumTarihi` format is `yyyy-MM-dd` or any other specific pattern. | **UNKNOWN.** It is unconstrained `xsd:string`. | Bad request or corrupted PII. | Yes before writes; preserve string in read evidence. | 4 |
| Timezone-less `xsd:dateTime` values use Europe/Istanbul and date filters are inclusive. | **UNKNOWN.** XSD allows values without a zone; range semantics are absent. | Missed/duplicated imports and wrong audit time. | Yes through documented examples/official guidance. | 2/3 |
| `KayitTarihi`, `BildirimTarihi` and `UretimTarihi` represent creation, effective or production instants with the same zone rules. | **UNKNOWN.** Names alone do not define temporal semantics. | Wrong ordering, grouping or legal effective date. | Yes. | 2/3/5 |
| `KunyeTuru` has a lookup exposed elsewhere in these WSDLs. | **UNKNOWN.** No clearly named künye-type lookup exists. | Query filters and displays cannot be mapped safely. | Yes. | 2 |
| `GidecekYerTuruId` is equivalent to `IsletmeTuru`/`GidecekYerIsletmeTuruId`. | **UNKNOWN.** Field names overlap but no schema relationship is declared. | Wrong destination classification. | Yes. | 2/4 |
| `GidecekIsyeriId` values share one ID namespace across hal-içi workplace, depot and HKS branch results. | **UNKNOWN.** Three operations return IDs without a common discriminated type. | Mapping collisions and wrong destinations. | Yes; store external type plus ID. | 2/4 |
| `UrunBirimi` and `MiktarBirimi` are interchangeable. | **UNKNOWN.** Separate operations exist and the former is not referenced elsewhere in these contracts. | Incorrect quantity/unit conversion. | Yes; keep datasets separate. | 2/5 |
| Product/unit conversions, allowed decimal scales and rounding rules are known. | **UNKNOWN.** `xsd:double` and lookup relations contain no precision rules. | Quantity rejection or reconciliation drift. | Yes before write/quantity consumption. | 4/5 |
| `MalinSatisFiyat`, `MalinAlisFiyat` and `RusumMiktari` include/exclude tax, commission or other charges in a defined currency. | **UNKNOWN.** No currency or basis semantics are provided. | Incorrect finance and rüsum reporting. | Yes before financial use. | 4/5 |
| Omitted primitive values are semantically the same as zero/false. | **NOT PROVEN and must not be assumed.** XSD element presence is optional. | Missing data becomes a false business fact. | Preserve absence; confirm requiredness. | 2 onward |

## 5. Dynamic reference-data assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| Numeric lookup IDs are permanent, globally stable and identical across TEST/PRODUCTION. | **UNKNOWN.** WSDL supplies IDs and names but no version/effective dates. | Hardcoded or copied IDs could create wrong notifications. | Yes; never hardcode and scope sync by environment/dataset. | 2 |
| Omission of a lookup row on refresh means it is deleted/inactive. | **UNKNOWN.** No active flag or deletion protocol exists. | Historical mappings could be destroyed. | Yes; use last-seen/stale history, no destructive sync. | 2 |
| Province/country/product reference data is identical for every account. | **UNKNOWN.** All calls require credentials. | A global cache may expose unavailable/wrong values. | Establish by comparison; initially cache with source environment/account context. | 2 |
| Workplace, depot and HKS branch results can be inferred from local branch name/address/tax number. | **UNKNOWN.** No matching guarantee exists. | Calls may be sent for the wrong legal workplace. | Require explicit tenant-admin approval. | 2 |
| Display-name matching is sufficient to connect HKS products/cins to `OfficialProduct`/`OfficialProductVariant`. | **NOT PROVEN.** Existing official source keys are catalogue identities, not live HKS IDs. | Product misclassification and wrong künye allocation. | Human-approved mapping; official codes where verified. | 2/3 |
| Existing `HKS_TEBLIG:*` source keys are HKS service `UrunId`/cins IDs. | **FALSE according to repository comments/seed design.** They are deterministic appendix source keys. | Direct reuse would send invalid external IDs. | No; an explicit mapping is required. | 2 |
| Existing official product `notificationUnit` text maps one-to-one to HKS `MiktarBirimId`. | **UNKNOWN.** Text is evidence only; no ID mapping exists. | Wrong unit submission/quantity accounting. | Yes through reference mapping. | 2/4 |
| A fixed refresh interval is mandated or sufficient for all datasets. | **UNKNOWN.** No freshness/SLA metadata exists. | Stale IDs or unnecessary service load. | Operational confirmation; start configurable and conservative. | 2/6 |

## 6. Incoming notification and physical acceptance assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| `BildirimciyeYapilanBildirimListesi` is the complete authoritative feed for all incoming goods relevant to a credential. | **UNKNOWN.** Authorization scope, retention and completeness are absent. | Incoming goods may be missed. | Yes; reconciliation with `TopluKunye`/other official workflow. | 2/3 |
| `TopluKunye` plate/document/date is a unique shipment identity. | **NOT PROVEN.** The response is a grouping query and contains multiple rows. | Duplicate or merged inbound shipments. | No assumption allowed; create a local batch ID and preserve each remote row. | 3 |
| `BildirimEtiket` and `TopluKunye` return the same künye set/details for equivalent filters. | **UNKNOWN.** DTO fields and query filters differ. | Inconsistent intake/reconciliation. | Compare read-only results and document intended use. | 2/3 |
| `UniqueId` is always present on incoming list rows. | **UNKNOWN.** It is optional by schema and not present in every künye-oriented DTO. | Deduplication cannot rely on it alone. | Yes; use layered evidence and manual review for missing identity. | 3 |
| `BelgeNo` or `AracPlakaNo` alone is unique. | **NOT PROVEN.** Both are optional strings and can be reused. | Cross-shipment merging. | Do not use alone. | 3 |
| HKS-declared quantity can be treated as physically received stock. | **NOT PROVEN and architecturally rejected.** Remote contract data is not local physical verification. | Overstated sellable stock/finance. | No; require local acceptance. | 3 |
| HAL may accept 492 KG physically against an HKS declaration of 500 KG without a specific HKS correction action. | Local inventory handling is clear, but regulatory handling is **REQUIRES OFFICIAL CONFIRMATION**. | Regulatory quantity may remain unreconciled or require a formal action. | Yes before production discrepancy workflow. | 3/4/5 |
| Missing, rejected, damaged, partial or wrong-product goods each require a particular HKS notification type/action. | **UNKNOWN.** WSDL lookup supplies dynamic notification types but not legal workflows. | Wrong regulatory response. | Yes. | 3/4 |
| An incoming notification's party/product can be auto-created as a HAL Producer/Product. | **NOT PROVEN and not recommended.** WSDL lacks local consent/data-quality rules. | Duplicate/master-data pollution and PII risk. | Product/domain policy decision; require reviewed mapping. | 3 |
| Remote data may be retained indefinitely for operational convenience. | **UNKNOWN.** WSDL has no retention authority. | PII/regulatory retention breach and storage growth. | Legal/security approval. | 2/3/6 |

## 7. Künye identity and regulatory quantity assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| One HAL `Lot` corresponds to exactly one HKS künye. | **NOT PROVEN and rejected by target architecture.** Physical provenance and regulatory identity have different lifecycles. | Inability to handle split/merge/multi-source stock. | No; use many-to-many association with quantities. | 3/5 |
| One sale item consumes exactly one lot or one künye. | **FALSE for current lots and unproven for künye.** Current sales support multiple lot allocations. | Incorrect FIFO/regulatory allocation. | No; model separate many-to-many allocations. | 5 |
| `KalanMiktar` is always current, strongly consistent and authoritative for allocation at sale time. | **UNKNOWN.** Read timing/concurrency guarantees are absent. | Regulatory oversubscription or false rejection. | Yes; use observed snapshots plus local reservations and reconciliation. | 3/5 |
| `KalanMiktar` equals initial quantity minus every downstream notification in a way HAL can reconstruct from these calls. | **UNKNOWN.** Complete lifecycle/event semantics are not exposed. | Local derived balance may disagree with HKS. | Yes; store local events and remote observations separately. | 5 |
| A reference künye may be split into multiple new künyes, merged, reused, or referenced only once. | **UNKNOWN.** Request has one optional `ReferansBildirimKunyeNo`; response semantics are absent. | Wrong cardinality or uniqueness constraint. | Yes; model non-exclusive reference relation. | 4/5 |
| The requested quantity is the quantity consumed from a reference künye. | **UNKNOWN.** No formal quantity equation is in WSDL. | Incorrect regulatory balance. | Yes before allocation/write. | 4/5 |
| `YeniKunyeNo` is always returned on success and is the only resulting regulatory identifier. | **UNKNOWN.** It is optional and `UniqueId` also returns. | Confirmation logic may fail or lose identity. | Yes; support incomplete response/reconciliation. | 4 |
| `AnalizStatus` blocks use/transfer/sale in a specific way. | **UNKNOWN.** Boolean name has no rule semantics. | Illegal sale or unnecessary stock block. | Yes before enforcing status. | 3/5 |
| A künye can be transferred across HAL organizations or HKS accounts. | **UNKNOWN.** Tenant/account ownership scope is absent. | Cross-tenant leakage or unusable identity. | Yes; default deny and never move rows across organizations. | 3/5 |
| HKS provides optimistic locking/version fields for künye quantity. | **NOT PRESENT in WSDL.** | Concurrent local/remote consumption can race. | Local version/reservations plus remote reconciliation required; official concurrency guidance needed. | 5 |

## 8. Trader, commission-agent and settlement assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| Every existing HAL `GoodsReceipt` is a purchase for the business's own account. | Proven by current code behavior, not by law: completion posts `PRODUCER_PURCHASE`. Historical business intent outside stored data is **UNKNOWN**. | Historical reporting/migration classification could be wrong for manually misused records. | Domain/accounting review of historical data. | 1 |
| `ProducerType` (`INDIVIDUAL`/`COMPANY`) can express trader versus commission-agent. | **FALSE by repository meaning.** It classifies producer legal/person form, not the receiving business model. | Party classification corruption and impossible mixed operation. | No; keep concepts separate. | 1 |
| Trader/commission-agent mode is fixed at organization, company or branch level. | **UNKNOWN.** Repository has no mode and real businesses may be mixed. | An overly rigid scope could block valid transactions or allow invalid ones. | Product/domain decision informed by customers; use administrative policy plus immutable transaction mode. | 1 |
| Commission stock creates no ordinary producer purchase payable at receipt. | Target accounting assumption based on the stated business model, not proven by WSDL/repository. | Financial posting could be incomplete for a specific legal arrangement. | Accounting/domain sign-off. | 1 |
| Producer net payable in commission flow is created only at settlement/icmal. | Target model; legal/accounting timing and accrual requirements are not in sources. | Liability timing and reports could be wrong. | Accounting/legal sign-off. | 5 |
| One consignment receipt settles once and against a single producer. | **UNKNOWN.** Partial settlements, pooled receipts and returns are not defined. | Settlement aggregate/cardinality may be too restrictive. | Domain discovery before Phase 5. | 1/5 |
| Sale proceeds can be attributed unambiguously to producer through lot allocation. | Current lot allocation supplies a basis, but commingling, adjustments and multiple künye/producer relations are **UNKNOWN**. | Incorrect producer settlement. | Domain rules and reconciliation design. | 5 |
| Commission, commercial charges, statutory rüsum and other deductions share the same reversal/tax treatment. | **UNKNOWN and must not be assumed.** | Incorrect settlement and audit. | Accounting/legal confirmation per component. | 5 |
| `ConsignmentReceipt` is the preferred HAL aggregate name users/regulation will recognize. | **DEFERRED naming decision.** Architecture recommends a separate aggregate; Turkish UI terminology needs product validation. | UI/domain language confusion, not contract correctness. | Product/domain confirmation. | 1 |

## 9. Rüsum and legal-rule assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| HKS-returned `RusumMiktari` is always the final amount legally owed by the HAL tenant. | **UNKNOWN.** WSDL supplies a number without debtor, basis, currency, finality or correction semantics. | Wrong liability and payment reporting. | Yes. | 4/5 |
| Existing generic `MARKET_FEE` is legally equivalent to HKS rüsum. | **NOT PROVEN and architecturally rejected.** It is an organization-defined commercial charge. | Statutory obligation loses legal basis/version/explanation. | No; keep separate models. | 5 |
| A single fixed percentage can calculate all rüsum. | **UNKNOWN and must not be encoded.** Role, venue, product/certification, dates and notification context may matter. | Incorrect statutory amount. | Legal/official rule source required. | 5 |
| Seller role, buyer role, hal inside/outside, product/certification and notification type are the complete set of legal inputs. | **UNKNOWN.** They are candidate explainability inputs, not an asserted law. | Rule engine may omit a decisive fact. | Legal analysis and versioned rule specification. | 5 |
| `DepoDTO.Halicimi` alone determines hal-inside/outside treatment. | **NOT PROVEN.** It is external metadata without a rüsum rule. | Wrong rate/obligation. | Yes. | 5 |
| Rüsum calculation date is sale date, notification date, receipt date or settlement date. | **UNKNOWN.** No rule is in WSDL. | Wrong version/rate selection. | Legal/accounting confirmation. | 5 |
| HKS response amount should overwrite a locally calculated amount. | **UNKNOWN.** Reconciliation/finality rules are absent. | Loss of explainability or unresolved discrepancy. | Store both asserted/calculated observations and define approved precedence. | 5 |
| Rüsum cancellation/reversal follows the sale reversal automatically. | **UNKNOWN.** WSDL exposes no reversal operation or legal workflow. | Remote/local statutory divergence. | Yes before cancellation rollout. | 4/5 |

## 10. Write, idempotency and correction assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| Reusing the same `UniqueId` makes `BildirimKaydet` idempotent. | **UNKNOWN.** Optional string presence is not an idempotency promise. | Duplicate regulatory notification/künye. | Yes; never blindly retry meanwhile. | 4 |
| A timeout means the HKS write failed. | **NOT PROVEN.** The server may have committed before the connection failed. | Duplicate mutation. | No assumption allowed; use `UNKNOWN_OUTCOME` and read reconciliation. | 4 |
| A business error is safe to retry unchanged. | **UNKNOWN.** Error taxonomy/retryability is absent. | Repeated invalid calls or duplicates. | Official error catalogue plus explicit retry classifier. | 4 |
| A locally cancelled sale/receipt may delete or cancel its HKS record. | **NOT PROVEN.** No delete/cancel operation exists. | Audit loss and regulatory inconsistency. | Yes; preserve local history and use official correction process. | 4/5 |
| HKS write confirmation can occur inside the same atomic transaction as HAL business completion. | **FALSE as an architectural safety choice.** A remote call cannot participate safely in the local database transaction. | Long locks and ambiguous rollback/remote commit. | No; use durable outbox and reconciliation. | 4 |
| The current HAL REST idempotency table is sufficient as an async HKS outbox. | **FALSE by repository design.** It stores synchronous REST replay state in the request transaction and has no worker/attempt/reconciliation lifecycle. | Lost/double sends or blocked transactions. | No; reuse concepts, not the table as-is. | 4 |
| Retrying one failed item from a prior batch is accepted and has defined semantics. | **UNKNOWN.** Batch behavior is undocumented. | Duplicate or rejected notification. | Yes; default single-item logical commands. | 4 |

## 11. Security, PII, evidence and retention assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| Existing BCrypt/JWT mechanisms can encrypt reversible HKS credentials. | **FALSE by mechanism/repository role.** Password hashing and token signing do not provide credential decryption. | Unusable credentials or unsafe custom crypto. | No; add a key-provider-backed encryption abstraction. | 1 |
| A static application-property encryption key is acceptable. | **NOT PROVEN and not recommended.** It co-locates ciphertext and key and blocks safe rotation. | Credential compromise. | Security/deployment approval for KMS/external secret/keystore. | 1 |
| Redacting only `Password` is sufficient. | **FALSE for this contract.** `ServicePassword` and potentially `UserName`/PII also require handling. | Secret/PII leakage. | Security policy; redact by XML local name before logging/storage. | 1/2 |
| Full raw SOAP envelopes can be retained because they aid support. | **UNKNOWN and unsafe without sanitization.** Requests carry credentials and both sides may carry PII. | Credential/PII breach and excessive retention. | Security/legal retention approval. | 2/4/6 |
| Sanitized payloads may be stored for a fixed duration not yet defined. | **DEFERRED.** WSDL has no retention rule. | Too little evidence or excessive PII storage. | Define per environment/data class before production. | 2/6 |
| Hashing a payload removes its PII obligations. | **NOT PROVEN.** Structured rows and retained sanitized XML can remain personal data. | Incorrect access/retention policy. | Privacy/security review. | 2/6 |
| HKS tax/person identifiers may be shown to every HAL user with branch access. | **UNKNOWN.** Current branch authorization does not define HKS PII roles. | Unauthorized disclosure. | Define HKS-specific permissions/masking. | 2/3 |
| Desktop-side storage of HKS credentials is needed. | **FALSE by target architecture.** Backend supplies credentials; desktop never receives them after persistence. | Expanded attack surface. | No. | 1 |

## 12. Multi-tenancy and mapping assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| A remote HKS ID is globally unique, so `external_id` alone is a safe unique key. | **UNKNOWN.** Environment, dataset, account or type scopes are not declared. | Cross-tenant collision/leakage. | No assumption allowed; scope keys by organization/environment/account/dataset/type as applicable. | 2 onward |
| Multiple HAL organizations may share one HKS account. | **UNKNOWN and unsafe by default.** | Credential/data leakage and ambiguous ownership. | Policy decision plus official/account-owner confirmation; default prohibit. | 1/2 |
| Multiple branches may map to one HKS workplace, or one branch to multiple workplaces. | **UNKNOWN.** | Incorrect uniqueness constraints/work routing. | Confirm operational model; preserve effective-dated mapping flexibility. | 1/2 |
| Global-looking reference data can be read from another tenant's cache if IDs/names match. | **NOT PROVEN and prohibited.** All calls are authenticated. | Cross-organization leakage and incorrect visibility. | No; publish globally only after verified equivalence and without tenant payload provenance. | 2 |
| A background worker can rely on ambient HTTP tenant context. | **FALSE for asynchronous work.** There is no user request context. | Cross-tenant execution. | No; job/command carries explicit organization/account identity. | 2/4 |
| Branch access alone authorizes account configuration, credential rotation, manual HKS retry or mapping approval. | **UNKNOWN.** Current permissions were not designed for HKS. | Excessive privileges. | Product/security authorization design. | 1/2/4 |

## 13. e-Transformation boundary assumptions

| Assumption / question | Status and reason it is not proven | Impact if wrong | Official verification? | Phase |
|---|---|---|---:|---|
| An HKS künye/notification ID is always required on each future e-Fatura/e-Arşiv/e-İrsaliye/e-Müstahsil line. | **UNKNOWN.** No e-document contracts were reviewed in Phase 0. | Premature coupling and invalid documents. | Defer to separate e-Transformation contract analysis. | Later roadmap |
| One e-document provider's model should own HKS state. | **NOT PROVEN and rejected.** HKS has its own regulatory identity/lifecycle. | Provider lock-in and circular dependency. | No; integrate through neutral ports/identifiers later. | Later roadmap |
| `SATIS`/`KOMISYON` and `HKS KUNYENO` fields have specific current document schemas or cardinalities. | **UNKNOWN.** Named future scenarios are not contract evidence. | Wrong mapping/schema design. | Separate official e-document analysis. | Later roadmap |

## 14. Assumptions intentionally adopted as HAL architecture decisions

The following are design decisions, not claims about HKS law. They can be implemented without pretending that the WSDL proves them:

1. Physical verification gates inventory creation; remote quantity alone never completes a receipt.
2. `Lot` and `HksKunye` remain distinct, joined by quantity-bearing associations.
3. Physical sale allocation and regulatory künye allocation remain distinct.
4. Purchase `GoodsReceipt` remains backward-compatible; commission intake uses a separate aggregate.
5. Transaction mode is immutable; organization/company/branch values are administrative policies/defaults.
6. HKS writes use a durable command/outbox and never hold a database transaction during SOAP I/O.
7. An ambiguous transport result becomes `UNKNOWN_OUTCOME` and must be reconciled before retry.
8. External reference IDs remain dynamic data and are never encoded as Java enums.
9. Credentials remain backend-only, encrypted using a versioned external key provider, and are redacted before any payload retention.
10. Rüsum has a separate statutory obligation model; generic commercial `MARKET_FEE` remains a commercial rule.

Any legal/business rule layered onto these safety decisions still requires the confirmations listed above.
