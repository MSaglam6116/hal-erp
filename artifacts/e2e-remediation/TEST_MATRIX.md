# PRE-HKS remediation verification matrix

- Run: `REMEDIATION-20260913-1029`
- Baseline: `6f71144` (`develop`)
- Application: real Electron dev renderer with the local Spring Boot backend
- Organization / branch: `TESTHAL01` / `MRK · Merkez Şube`

## Automated verification

| ID | Check | Result | Evidence |
|---|---|---|---|
| AUTO-01 | V38 populated schema -> V39, all-table count/hash preservation | PASS | `logs/backend-focused.log`, `logs/backend-full-rerun.log` |
| AUTO-02 | Flyway validate and repeat migrate (0 pending) | PASS | `V39_UPGRADE` evidence in backend logs |
| AUTO-03 | Submission rollback, response replay, payload conflict, tenant/actor isolation | PASS | `PreHksRemediationPostgresTests`, 10/10 |
| AUTO-04 | Full backend regression | PASS | 396 tests; 0 failures; 0 errors; 1 conditional skip; `logs/backend-full-rerun.*` |
| AUTO-05 | Desktop TypeScript typecheck | PASS | exit 0; `logs/typecheck.*` |
| AUTO-06 | Desktop production build | PASS | exit 0; 169 renderer modules; `logs/build.*` |
| AUTO-07 | Document summary | PASS | 3/3; `logs/document-summary.*` |
| AUTO-08 | Receipt weights | PASS | 6 scenarios; `logs/receipt-weights.*` |
| AUTO-09 | Unsaved changes / renderer submission contracts | PASS | 23 scenarios; `logs/unsaved-changes.*` |
| AUTO-10 | P5 smoke contracts | PASS | 8/8; `logs/p5.*` |
| AUTO-11 | Business numbering | PASS | 5/5; `logs/business-numbering.*` |
| AUTO-12 | Official catalog | PASS | 6/6; `logs/official-catalog.*` |
| AUTO-13 | Subscription purchase | PASS | 9/9; `logs/subscription-purchase.*` |
| AUTO-14 | Tenant subscription corrected fixture rerun | PASS | 11/11; `logs/tenant-subscription-rerun.*` |
| AUTO-15 | PRE-HKS renderer remediation suite | PASS | 5/5; `logs/pre-hks.*` |

## Original defect rerun

| ID | Original defect | Electron scenario and actual result | Result | Screenshots |
|---|---|---|---|---|
| DEF-01 | Customer rapid double submission | Two same-tick Save clicks; button disabled as `Kaydediliyor…`; one `MUS-000003`, one record, one CREATE audit | PASS | 002–004, 009 |
| DEF-02 | Customer CREATE audit missing | Fresh `MUS-000004`; exactly one CUSTOMER CREATE with readable name/reference, ADMIN, correct organization and timestamp | PASS | 008–009 |
| DEF-03 | Producer CREATE audit missing | Rapid Save produced one `URE-000002`; exactly one readable PRODUCER CREATE | PASS | 010–013 |
| DEF-04 | Customer Listeye Dön dirty bypass | Shared dialog shown; Stay preserved input; Discard saved nothing; successful save cleared dirty state | PASS | 005–008 |
| DEF-05 | Insufficient stock user error | 999 KG sale blocked; Turkish readable DOMATES · PEMBE message showed requested/available values and no UUID; no stock/receivable effect; 30 KG retry completed once | PASS | 020–022, 046–047 |
| DEF-06 | Cancelled THS/ODM dashboard inflation | Active/cancelled 400+10 collection and 1,000+10 payment reconciled to effective 400/1,000 in ledgers, reports and dashboard | PASS | 025–033 |
| DEF-07 | Note/reminder audit labels | Fresh reminder and created/updated note display readable titles as primary audit identity | PASS | 041–045 |

## Double-submit GUI regression

| Operation | Interaction | Result | Evidence |
|---|---|---|---|
| Customer create | Same-tick double Save with latency | PASS — one `MUS-000003`, one audit CREATE | 002–004 |
| Producer create | Same-tick double Save | PASS — one `URE-000002`, one audit CREATE | 010–013 |
| Goods Receipt draft | Rapid create with request hold | PASS — one `MKB-000003` | 014–015 |
| Goods Receipt finalize | Rapid confirmation with request hold | PASS — completed once, one 100 KG movement | 016–017, 047 |
| Sale draft | Rapid create with request hold | PASS — one `STS-000003` | 018–019 |
| Sale finalize | Rapid confirmation with request hold | PASS — completed once, one 30 KG movement | 021–022, 047 |
| Customer Collection | Rapid submit with request hold | PASS — one active `THS-000003` | 024–026 |
| Producer Payment | Rapid submit with request hold | PASS — one active `ODM-000003` | 027–030 |
| Treasury Transfer | Rapid confirmation with request hold | PASS — one `KTR-000002`; reversal restored both accounts | 034–037 |
| Subscription Order | Same-tick double request with request hold | PASS — one `HAL-SIP-000085`; cancelled after proof | 039–040 |
| Stock Adjustment | Same-tick confirmation with request hold | PASS — one `SDZ-000002`; reversal restored stock | 049–052 |
| Stock Transfer | A distinct target branch is required; TESTHAL01 contains only MRK | BLOCKED — no unsafe same-branch transaction attempted | 053 |

## Reconciliation

| Area | Expected | Actual | Result |
|---|---|---|---|
| Customer current account | 750 sale − 400 effective collection = 350 TL | 350 TL; cancelled 10 TL plus reversal nets zero | PASS |
| Producer current account | 1,250 receipt − 1,000 effective payment = 250 TL | 250 TL; cancelled 10 TL plus reversal nets zero | PASS |
| Dashboard collection | 400 TL | 400 TL | PASS |
| Dashboard producer payment | 1,000 TL | 1,000 TL | PASS |
| Treasury | Cash 4,400 TL; Bank 0 TL after reversed transfer | Cash 4,400 TL; Bank 0 TL | PASS |
| DOMATES · PEMBE inventory | +100 receipt −30 sale +5 adjustment −5 reversal = 70 KG | 70 KG | PASS |
| Receipt/Sale stock posting | One receipt and one sale movement | Exactly two business movements on LOT-000005 | PASS |
| Failed 999 KG sale | No completion, stock movement, or receivable | Draft remained unposted; all effects zero | PASS |
| Audit | Exactly-once CREATE and correct scope/actor for exercised records | One matching CREATE per entity; ADMIN and organization scope correct | PASS |

## Not run by design

- The complete original 262-case acceptance campaign was not rerun; this campaign targeted the seven failed cases and transaction replay risks as instructed.
- Windows installer packaging was not run. `npm run build` is the required production build; packaging is a separate distribution operation.
- No HKS operation or implementation work was performed.
