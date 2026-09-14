# PRE-HKS remediation final verification

## 1. Environment

- Verification date: 2026-09-13 (Europe/Istanbul)
- Backend: Java 21 / Spring Boot / PostgreSQL / Flyway
- Desktop: Electron dev renderer at localhost:5173 connected to the real local backend
- Test organization: `TESTHAL01` — Anadolu Hal Test
- Test user: `admin` / displayed actor `ADMIN` / Test Yönetici
- Selected branch: `MRK · Merkez Şube`

## 2. Branch

`develop`, tracking `origin/develop`. No branch switch, stage, commit, push, reset or restore was performed.

## 3. Baseline commit

`6f71144` — `test: add pre-HKS E2E acceptance evidence`.

## 4. Run ID

`REMEDIATION-20260913-1029`. The interrupted run was resumed in place; no second run directory or ID was created.

## 5. Implementation state

The completed remediation remains uncommitted in the working tree. It covers all seven confirmed defects, V39, transactional submission receipts, frontend synchronous submission locks, and focused tests. Verification did not redesign production behavior.

## 6. V39 clean migration verification

**PASS.** `backend/src/main/resources/db/migration/V39__create_submission_receipts.sql` exists exactly once and no V40 exists. An isolated schema migrated through V39 and Hibernate `ddl-auto=validate` application startup validation succeeded. V39 adds only `create_submissions`, with UUID primary key, organization/actor/operation/request key scope, request hash, JSONB committed response and timestamp. Its organization FK, composite actor/organization FK and scoped unique constraint were validated.

## 7. V38 -> V39 populated upgrade result

**PASS.** The rehearsal explicitly targeted V38, populated customer, producer, product, completed receipt/sale, inventory and financial ledgers, active/cancelled collections and payments, treasury data, catalog price and subscription data, then applied exactly one migration to V39. Count and MD5 snapshots of every pre-existing table were identical before and after. `create_submissions` started empty. Evidence is the `V39_UPGRADE` record in `logs/backend-focused.log` and `logs/backend-full-rerun.log`.

## 8. Flyway validate/repeat result

**PASS.** Flyway validate succeeded after V39; a second migrate applied zero migrations. No checksum/order issue was found. Failed business transactions rolled back the submission claim; committed requests replayed their response; changed payload with the same key returned conflict; organization and actor scopes remained isolated.

## 9. Full backend regression

**PASS.** Persisted final rerun:

- Command: `mvn clean test`
- Tests: **396**
- Failures: **0**
- Errors: **0**
- Skipped: **1**
- Duration: **1243.959 seconds** (Maven total 20:42)
- Result: `BUILD SUCCESS`
- Finished: 2026-09-13T09:38:23.695Z

The single skip is `com.halerp.backend.p5.P51DesktopSmokeTests`, an explicitly opt-in GUI launcher. The earlier failing 394-test attempt remains in `backend-full.*` as history; it was superseded by this successful rerun after narrow test-compatibility corrections.

## 10. Desktop regression commands/results

| Command | Result | Persisted detail |
|---|---|---|
| `npm run test:document-summary` | PASS | 3/3; 0.729 s |
| `npm run test:receipt-weights` | PASS | 6 named scenarios; 1.520 s |
| `npm run test:unsaved-changes` | PASS | 23 named scenarios; 3.455 s |
| `npm run test:p5` | PASS | 8/8; 0.768 s |
| `npm run test:business-numbering` | PASS | 5/5; 1.146 s |
| `npm run test:official-catalog` | PASS | 6/6; 1.032 s |
| `npm run test:tenant-subscription` | PASS on rerun | 11/11; 1.077 s |
| `npm run test:subscription-purchase` | PASS | 9/9; 0.803 s |
| `node --test tests/preHksRemediation.test.cjs` | PASS | 5/5; 0.810 s |

The initial tenant-subscription run failed four source-contract assertions because its test fixture did not recognize the new `useRef` import. The fixture was corrected with an instrumentation assertion; the maintained rerun passed 11/11. Both logs are retained.

## 11. Typecheck

**PASS.** `npm run typecheck` exited 0 in 1.107 seconds. The production build also ran the same `tsc --noEmit` step successfully.

## 12. Production build

**PASS.** `npm run build` exited 0 in 5.262 seconds. Electron Vite built main (2 modules, 594 ms), preload (1 module, 17 ms), and renderer (169 modules, 2.04 s) outputs.

## 13. Defect 1 — Customer rapid double submission

**PASS.** Existing valid Electron evidence was reused as instructed. Two same-tick Save clicks with real request latency changed the action to disabled `Kaydediliyor…`. Exactly one customer (`RM-1029 Çift Tık Müşteri`), one business number (`MUS-000003`) and one CUSTOMER CREATE audit were produced. The audit actor is ADMIN, organization scope is correct, and its readable name/reference are present. Screenshots 002–004 and 009.

## 14. Defect 2 — Customer CREATE audit

**PASS.** Fresh `RM-1029 Audit Müşteri` / `MUS-000004` has exactly one CUSTOMER CREATE event, readable name and MUS reference, ADMIN actor, correct organization and timestamp. No duplicate event exists. Screenshots 008–009.

## 15. Defect 3 — Producer CREATE audit

**PASS.** Rapid Save produced one `RM-1029 Çift Tık Müstahsil` / `URE-000002`. Audit contains exactly one PRODUCER CREATE with readable name, URE reference, ADMIN actor, organization and timestamp. Screenshots 010–013. The GUI operation completed too quickly for screenshot 010 to show a long pending state; the single record/audit plus passing mounted renderer lock test provide the complete evidence.

## 16. Defect 4 — Customer dirty Listeye Dön

**PASS.** The shared `Kaydedilmemiş değişiklikler` dialog displayed the required message and actions. `Sayfada Kal` retained the entered value. A second attempt with `Kaydetmeden Çık` navigated to the list without creating the temporary customer. A successful customer save cleared dirty state, and later navigation displayed no stale dialog. Screenshots 005–008.

## 17. Defect 5 — Insufficient stock

**PASS.** Completing `STS-000003` at 999 KG was rejected by the server while available stock was 100 KG. The UI showed:

`Yetersiz stok`  
`DOMATES · PEMBE için yeterli stok bulunmuyor.`  
`Talep edilen: 999 KG`  
`Kullanılabilir: 100 KG`

No UUID or raw English exception was visible. The sale remained DRAFT with no allocation, inventory movement or customer receivable. Editing the same draft to 30 KG and retrying completed once, proving legitimate retry. Screenshots 020–022 and inventory evidence 046–047.

## 18. Defect 6 — Dashboard cancelled THS / ODM

**PASS.** Controlled transactions were:

- `THS-000003`: 400 TL COMPLETED
- `THS-000004`: 10 TL CANCELLED with one +10 reversal
- `ODM-000003`: 1,000 TL COMPLETED
- `ODM-000004`: 10 TL CANCELLED with one +10 reversal

The customer ledger closes at 350 TL (750 sale − 400 effective collection); the producer ledger closes at 250 TL (1,250 purchase − 1,000 effective payment). Filtered reports retain both active/cancelled rows while totaling 400 TL and 1,000 TL. The dashboard independently shows exactly 400 TL and 1,000 TL. Screenshots 025–033.

## 19. Defect 7 — Note/reminder audit label

**PASS.** A fresh `RM-1029 Audit Hatırlatma` and a fresh note created as `RM-1029 Audit Notu`, then updated to `RM-1029 Audit Notu Güncel`, appear as the primary audit identity. UUID remains available only under the technical identity disclosure. Screenshots 041–045.

## 20. Double-submit GUI matrix

| Operation | Result | Observed business effect |
|---|---|---|
| Customer create | PASS | one `MUS-000003`, one CREATE audit |
| Producer create | PASS | one `URE-000002`, one CREATE audit |
| Goods Receipt draft | PASS | one `MKB-000003` |
| Goods Receipt finalize | PASS | one completion and one +100 KG movement |
| Sale draft | PASS | one `STS-000003` |
| Sale finalize | PASS | one completion and one −30 KG movement |
| Customer Collection | PASS | one `THS-000003` / 400 TL effect |
| Producer Payment | PASS | one `ODM-000003` / 1,000 TL effect |
| Treasury Transfer | PASS | one `KTR-000002`; two transfer legs, later balanced by reversal |
| Subscription Order | PASS | one `HAL-SIP-000085` from two same-tick clicks; then cancelled |
| Stock Adjustment | PASS | one `SDZ-000002`; one 5 KG effect, later reversed |
| Stock Transfer | BLOCKED | TESTHAL01 has only MRK, so no distinct safe target exists; screenshot 053 proves the environment limitation |

For every executed rapid-click case, the primary action became disabled/pending and only one corresponding mutation request/business reference was recorded. Goods Receipt and Sale finalization were also exercised under repeated confirmation clicks.

## 21. Financial reconciliation

**PASS.** Customer and producer ledgers, filtered reports and dashboard agree. There is no duplicate receivable/payable or duplicate collection/payment. Cancelled 10 TL operations are preserved with compensating movements and contribute zero to effective totals.

## 22. Inventory reconciliation

**PASS.** DOMATES · PEMBE received +100 KG on `LOT-000005`, sold −30 KG once, and closes at 70 KG. The failed 999 KG completion created no stock movement. The verification stock adjustment added 5 KG once and its append-only reversal removed 5 KG, returning final stock to 70 KG. No inventory drift remains. Screenshots 046–052.

## 23. Audit reconciliation

**PASS.** API and UI review found one matching CREATE for each remediation customer, producer, goods receipt, sale, collection, payment, treasury transfer, subscription order, stock adjustment, reminder and note. Event actor is ADMIN and organization ID is consistently `2508e293-19ff-4be9-b273-1c0fe07fda90`; branch-owned events use MRK. Business references and readable labels are present where supported. Idempotent/repeated interactions did not duplicate CREATE audits.

## 24. Screenshot count

**53 PNG screenshots** under `artifacts/e2e-remediation/screenshots/`. Every file is mapped in `SCREENSHOT_INDEX.md`. Transitional screenshots 029 and 038 are retained honestly; settled proof is provided by 030 and 039–040.

## 25. BLOCKED cases

- Stock Transfer real-GUI repeated submission: **BLOCKED by test data topology**. The organization exposes only MRK as both source and target; creating a same-branch transfer would be invalid and would not test commercial posting. The request hardening has passing focused automated coverage, but GUI PASS is not claimed.

No original defect case is blocked.

## 26. NOT RUN cases

- Full original 262-case acceptance campaign: intentionally not rerun per verification scope.
- Windows NSIS installer packaging: not required; production `npm run build` passed.
- HKS work: outside scope and not started.

## 27. Remaining risks/findings

- Stock-transfer repeated submission lacks a real two-branch GUI run in this environment. This is a coverage finding, not an observed product failure.
- Desktop request replay relies on the `Idempotency-Key` header supplied by the maintained client. Legacy clients omitting it retain prior behavior.
- The live runtime needed launch-only public-schema selection after the full database tests had affected the shared pool’s schema state. No source/configuration change was made; future campaigns should isolate regression and GUI databases.
- Historical note/reminder audits are append-only and remain without backfilled labels, as intended.

## 28. Verification-time code changes

No production code was changed during the resumed GUI campaign. Earlier in this same verification run, narrow test-only corrections were made to:

- pin V38-specific subscription migration tests to migration 38;
- expand the V38 -> V39 populated rehearsal and isolate its search path;
- correct the tenant-subscription source-contract fixture for the added `useRef`, with instrumentation assertion.

All affected focused tests and the full backend/desktop regressions subsequently passed.

## 29. Temporary files removed/retained

Removed after verification:

- `desktop/.tmp-remediation-tsconfig.json`
- temporary GUI/application driver scripts under `artifacts/e2e-remediation/`
- temporary focus executable
- temporary evidence-hash verifier

Retained: command JSON/logs, GUI action/network logs, `run.json`, all 53 screenshots, and the four Markdown evidence reports. No maintained source or automated test was removed.

## 30. Original acceptance baseline integrity

**PASS.** `git diff --exit-code -- artifacts/e2e-acceptance` exited 0. All **182** original PNG files were rehashed against `run.json`: count 182, zero hash mismatches, zero missing files.

## 31. git diff --check

**PASS (exit 0).** Git printed only expected LF-to-CRLF working-copy conversion notices; no whitespace error was reported.

## 32. git status

- Branch: `develop`; HEAD `6f71144`; tracking `origin/develop`
- Staged files: none (`git diff --cached --name-only` was empty)
- Modified tracked files: 49
- Untracked implementation/evidence remains available for review, including V39, focused tests, implementation report and this remediation evidence directory
- Tracked diff stat: 49 files changed, 372 insertions, 101 deletions
- V39: exactly one (`V39__create_submission_receipts.sql`)
- V40: absent
- No commit or push occurred

## 33. Final recommendation

PASS WITH FINDINGS
