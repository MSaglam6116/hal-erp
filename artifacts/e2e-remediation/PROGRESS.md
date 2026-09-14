# REMEDIATION-20260913-1029 — verification progress

This is the authoritative resume checkpoint for the same verification run. Do not initialize a new run or rerun successful commands below.

## Completed command verification

- Repository integrity: `develop` at baseline HEAD `6f71144`; no staged files; V39 exists once; no V40; original acceptance tree unchanged at the recorded checks.
- V39 clean migration/Hibernate validation, populated V38 -> V39 migration, all-table count/hash preservation, FK/unique validation, Flyway validate, and repeat migrate (zero pending) passed in `PreHksRemediationPostgresTests`.
- V39 request semantics passed: rollback removes a failed claim, committed response replay works, changed payload conflicts, and tenant/actor scopes remain isolated.
- Focused backend run: 16 tests, 0 failures/errors/skips, 378.386 seconds (`logs/backend-focused.*`).
- Full backend rerun: 396 tests, 0 failures, 0 errors, 1 conditional skip, 1243.959 seconds, BUILD SUCCESS (`logs/backend-full-rerun.*`). The skipped test is the opt-in `P51DesktopSmokeTests` GUI launcher.
- Desktop typecheck and production build passed (`logs/typecheck.*`, `logs/build.*`).
- Desktop document-summary, receipt-weights, unsaved-changes, P5, business-numbering, official-catalog, subscription-purchase, pre-HKS, and corrected tenant-subscription suites passed. The superseded initial tenant-subscription failure is retained in its original log; the rerun passed 11/11.

## Completed real-Electron verification

- Defect 1 PASS: rapid customer Save produced one `MUS-000003`, one record and one CREATE audit; in-flight button disabled.
- Defect 2 PASS: fresh `MUS-000004` has exactly one readable CUSTOMER CREATE audit with actor ADMIN, organization and timestamp.
- Defect 3 PASS: rapid producer Save produced one `URE-000002` and exactly one readable PRODUCER CREATE audit.
- Defect 4 PASS: shared dirty dialog appeared; Stay preserved input; Discard left without save; successful save cleared dirty state.
- Defect 5 PASS: `STS-000003` at 999 KG remained DRAFT with no stock/receivable effect and showed Turkish, readable stock error without UUID; retry at 30 KG completed once.
- Defect 6 PASS: `THS-000003` 400 active plus cancelled `THS-000004` 10 yielded effective 400; `ODM-000003` 1,000 active plus cancelled `ODM-000004` 10 yielded effective 1,000. Filtered reports and dashboard agree.
- Defect 7 PASS: `RM-1029 Audit Hatırlatma` and `RM-1029 Audit Notu` / `... Güncel` are the primary visible audit labels; UUID remains only under technical identity.

## Double-submit GUI matrix

- PASS: customer create, producer create, goods-receipt draft, goods-receipt finalize, sale draft, sale finalize, customer collection, producer payment, treasury transfer, subscription order, and stock adjustment.
- Stock adjustment `SDZ-000002` was created once under rapid confirmation clicks, then reversed; final stock returned to 70 KG.
- BLOCKED (environment): stock transfer could not be safely executed because TESTHAL01 contains only MRK. The actual form shows MRK as the sole source/target option. Focused automated coverage for its request hardening passed, but GUI execution is not claimed.

## Reconciliation

- Inventory: DOMATES · PEMBE has one 100 KG receipt and one 30 KG sale on `LOT-000005`, leaving 70 KG. The failed 999 KG sale made no movement. The 5 KG verification adjustment and reversal net to zero.
- Customer ledger: 750 sale - 400 effective collection = 350 TL; cancelled 10 TL collection nets to zero.
- Producer ledger: 1,250 receipt - 1,000 effective payment = 250 TL; cancelled 10 TL payment nets to zero.
- Treasury: RM-1029-KASA 4,400 TL and RM-1029-BANKA 0 TL after `KTR-000002` and its reversal.
- Audit API/UI: one CREATE each for remediation customer, producer, receipt, sale, collections, payments, transfer, subscription order, adjustment, note and reminder; actor ADMIN and organization scope agree. Note/reminder labels are readable.

## Runtime interruption classification

The earlier logout occurred while the full database regression shared the live database pool; another later logout followed normal session expiry after hours. Runtime recovered by selecting the existing public schema in launch-only arguments. No production authentication/configuration behavior was changed, and the subsequent GUI campaign remained stable.

## Evidence status

- Screenshots 001–053 exist under `screenshots/`.
- Screenshots 029 and 038 capture transitional/negative attempts; settled proof is in 030 and 039–040 respectively. They remain retained as honest execution evidence.
- TEST_MATRIX, SCREENSHOT_INDEX and FINAL_REPORT are complete. Temporary helpers were removed. Baseline hash/diff checks and final Git integrity passed. Final recommendation: `PASS WITH FINDINGS` solely because the real-GUI stock-transfer case requires a second branch that this test organization does not have.
