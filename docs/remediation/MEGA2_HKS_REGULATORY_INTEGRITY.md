# Mega 2 — HKS / Regulatory Integrity

This campaign remediates only B15–B20. It establishes source-provable local integrity; it is not HKS/provider or legal certification. HKS transport, scheduling, and automatic dispatch remain disabled by default.

## S5-C3 / B15 — Sale-state gating — DONE

- Root: sale-origin HKS work could be created or advanced from stale source evidence without making the current authoritative Sale state decisive.
- Invariant: a sale allocation may create or advance new HKS work only while its organization-owned Sale is currently `COMPLETED`. The allocation and Sale are reloaded through locking repository paths. Cancellation/ineligibility prevents new work but does not delete prior external history or fabricate an official reversal.
- Migration: none.
- Tests: `HksNotificationSaleSourceEligibilityTests` and the final-dispatch guard coverage in `HksDispatchTransactionsSaleGuardTests`.

## S8-C1 / B16 — Queue/worker eligibility — DONE

- Root: durable queue presence could outlive current dispatch eligibility, and disabled SALE work could affect candidate/predecessor selection.
- Invariant: candidate selection filters SALE work when the SALE dispatch gate is disabled; the final committed pre-network step rechecks the gate, tenant-owned source, allocation, and current Sale status. Stale/disabled work makes no provider call, does not mutate Sale state, and does not erase prior evidence.
- The legacy claim query excludes SALE work by default; SALE candidates are available only through the explicit gate-aware claim query.
- Migration: none.
- Tests: `HksDispatchTransactionsSaleGuardTests` and `HksSubmissionWorkerTests`.

## S8-C2 / B17 — Frozen incoming evidence — DONE

- Root: terminal inbound evidence could still be enriched or verified after conversion/cancellation, allowing mutable HKS/master evidence to redefine historical receiving truth.
- Invariant: `CONVERTED` and `CANCELLED` inbound shipments reject enrichment, verification, acknowledgement, and evidence attachment. The guard is repeated after the row is locked before mutation. Completed receipt history and the evidence actually used remain unchanged.
- Migration: none.
- Tests: `InboundShipmentWorkflowTests`, `InboundShipmentConversionTests`, and `InboundShipmentDomainTests`.

## S8-C3 / B18 — Location/rüsum evidence — DONE

- Root: absence of an observed in-hall reference could be interpreted as proof of an outside-hall sale.
- Invariant: only an `OBSERVED` workplace mapping with a recognized current workplace type yields `IN_HALL` or `OUTSIDE_HALL`. Missing, unobserved, ambiguous, or unknown evidence yields `NEEDS_REVIEW`; display names are not regulatory identity.
- Recognized workplace types reflect only repository-established behavior. Completeness and official semantics remain `UNVERIFIED_REGULATORY_CONTRACT`.
- Migration: none.
- Tests: `HksRusumCalculationServiceTests` and `HksProductAndWorkplaceMappingTests`.

## S8-C4 / B19 — Physical product/allocation binding — DONE

- Root: approved product mapping and aggregate quantities were insufficient to prove that the notification represented the actual physical SaleItem and consumed destination lot.
- Invariant: SALE notification creation validates the mapping against the authoritative SaleItem product, official variant, physical unit, and each actual allocation/lot binding. Recorded bindings must fully cover the allocation quantity. The consumed destination lot remains the physical source; Mega 1 transfer/producer ancestry is not substituted for it.
- Migration: none.
- Tests: `HksNotificationSaleSourceEligibilityTests` covers accepted physical binding and rejected product/variant/unit substitutions.

## S8-C5 / B20 — Immutable assessment provenance — DONE

- Root: an assessment was located only by allocation and could be reused or recomputed from newer mutable notification/mapping data without immutable proof of the inputs originally assessed.
- Invariant: each newly proven assessment binds once to its input notification and a deterministic SHA-256 evidence fingerprint. Same frozen inputs reuse the assessment; different evidence conflicts instead of replacing it. Recompute uses the assessment's original notification, rejects legacy unknown provenance, and rejects changed frozen product/workplace mapping versions.
- Fingerprint material is canonical local evidence only: allocation/SaleItem/product/variant/quantity/unit/price; relevant notification inputs; mapping identities, versions, codes and observed status; and the derived classification/rate/result evidence actually used. Decimal formatting is canonical. It contains no credential, secret, raw provider payload, or entity `toString()` output.
- `NEEDS_REVIEW` recomputation remains the existing controlled local flow for configuration that was previously absent. It does not search for or substitute a newer notification. Submitted/official evidence is not destructively rewritten.
- Migration: V58.
- Tests: `HksRusumCalculationServiceTests`, `HksRusumAssessmentTests`, and `HksRusumAssessmentServiceProvenanceTests`.

## V58 and legacy rows

`V58__hks_regulatory_input_provenance.sql` additively adds `input_notification_id` and 64-character `input_evidence_hash`, an organization-aware foreign key, a pair-presence/hash-length check, an index, and an immutable-update trigger. New proven rows populate both columns. Legacy rows retain both as `NULL` and therefore explicitly mean unknown/unproven provenance; no guessed backfill is performed. A recompute request for such a legacy row fails closed for explicit review.

V57 and earlier migrations are unchanged. No destructive history rewrite or live reconciliation was performed.

## Verification

- Checkpoint A: 19 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint B: 68 tests, 0 failures, 0 errors, 0 skipped.
- Additional provenance-focused run: 28 tests, 0 failures, 0 errors, 0 skipped.
- Additional manual-retry safety run: 2 tests, 0 failures, 0 errors, 0 skipped.
- Final combined Mega 2 run: 89 tests, 0 failures, 0 errors, 0 skipped.
- PostgreSQL/Testcontainers: not required for this source/unit-level patch; no DB-backed test was run.
- External database calls: none.
- External provider calls: none; all provider behavior used mocks/fakes.
- Historical reconciliation: intentionally not executed. Legacy unknown-provenance rows require operator/provider evidence before any later authorized reconciliation.

## Contract boundaries

- `UNVERIFIED_PROVIDER_CONTRACT`: live HKS response/status, retry/idempotency, cancellation/reversal, and supersession semantics were not certified.
- `UNVERIFIED_REGULATORY_CONTRACT`: official workplace-type completeness, statutory rüsum rates, legal unit conversion, rate correctness, and official correction policy were not inferred or changed.
- S8-C6, S8-C7, S8-C8, and every finding outside B15–B20 remain open and untouched.
