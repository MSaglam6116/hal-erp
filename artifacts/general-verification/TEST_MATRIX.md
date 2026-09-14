# HAL ERP General Verification Test Matrix

- Run ID: `GENERAL-20260914-0932`
- Date: 14 September 2026 (Europe/Istanbul)
- Branch / HEAD: `develop` / `6f71144`
- Scope: current working tree, including the pre-existing uncommitted pre-HKS remediation set

| Area | Check | Result | Evidence / note |
|---|---|---:|---|
| Repository | Branch, HEAD, status, log, diff check/stat, untracked audit | PASS WITH FINDING | Correct branch/HEAD; no staged files or whitespace errors; remediation remains uncommitted and the tree is intentionally dirty. |
| Static | Conflict markers, critical TODO/FIXME/HACK, debug bypasses | PASS | No matches in production source. |
| Static | Money/quantity floating point | PASS | No commercial floating-point fields; two `double` casts are pagination arithmetic only. |
| Static | Physical deletion / disabled security | PASS | No production repository delete calls found; stateless default-deny security and method security remain enabled. |
| Static | HKS / e-document partial implementation | PASS | HKS references are reviewed official-catalog source labels/data only; no HKS or e-document network implementation found. |
| Flyway | Versions/order/duplicates | PASS | Exactly V1–V39, one file per version; V1–V38 unchanged; V39 is the only uncommitted migration. |
| Flyway | Live startup validate/repeat migrate/Hibernate validate | PASS | 39 migrations validated; public schema already V39; zero migrations applied; application started successfully. |
| Flyway | Populated V38→V39 upgrade | PASS | Fresh maintained test rerun: one migration, unchanged pre-existing table digests, constraints valid, repeat migrate zero. |
| Backend | `mvn clean test` | PASS | 396 run; 395 passed; 0 failures; 0 errors; 1 conditional skip; 23:15. |
| Desktop | `npm run test:document-summary` | PASS | 3/3. |
| Desktop | `npm run test:receipt-weights` | PASS | 6 named scenarios. |
| Desktop | `npm run test:unsaved-changes` | PASS | 23 named scenarios. |
| Desktop | `npm run test:p5` | PASS | 8/8. |
| Desktop | `npm run test:business-numbering` | PASS | 5/5. |
| Desktop | `npm run test:official-catalog` | PASS | 6/6. |
| Desktop | `npm run test:tenant-subscription` | PASS | 11/11. |
| Desktop | `npm run test:subscription-purchase` | PASS | 9/9. |
| Desktop | `node --test tests/preHksRemediation.test.cjs` | PASS | 5/5. |
| Desktop | `npm run typecheck` | PASS | Exit 0. |
| Desktop | `npm run build` | PASS | Exit 0; main 2 modules, preload 1, renderer 169. |
| Startup | Real backend + health | PASS | Normal startup; HTTP 200 `UP`; graceful shutdown. |
| Startup | Real Electron process/renderer | PASS | Electron/Vite opened HAL ERP login renderer; no fatal main/renderer output. |
| Startup | TESTHAL01 login, MRK, sidebar, dashboard | PASS (REUSED) | Exact-working-tree real-Electron remediation evidence 001 and historical acceptance evidence; desktop does not persist tokens and no plaintext credential was available for a safe fresh login. |
| Customer | List/create/number/edit/detail/ledger | PASS (REUSED) | Acceptance 008–016, 047, 057–058; remediation 002–009 confirms single create/audit and dirty guard after current changes. |
| Producer | List/create/number/edit/detail/ledger | PASS (REUSED) | Acceptance 017–026, 069; remediation 010–013 confirms current single create/audit. |
| Goods receipt | Draft, calculation, save/finalize, stock/payable | PASS (REUSED) | Acceptance 032–046; remediation 014–017 and 046–047. |
| Sale | Draft, calculation, finalize, stock/receivable | PASS (REUSED) | Acceptance 047–058; remediation 018–022 and 046–047. |
| Inventory | Stock/movements/adjustment/reconciliation | PASS (REUSED) | Acceptance 073–085, 131–134, 169, 180–181; remediation 046–052. |
| Inventory | Real branch-to-branch transfer | BLOCKED | TESTHAL01 exposes only MRK; same-branch rejection passed and automated transfer regression passed. |
| Finance | Collection/payment/treasury and ledgers | PASS (REUSED) | Acceptance 057–072, 086–102, 135–142, 170–173; remediation 023–037. |
| Notes | Reminder/note create/update/persistence | PASS (REUSED) | Acceptance 103–121; remediation 041–045 validates current readable audit labels. |
| Reports | Representative operational/financial reports | PASS (REUSED) | Acceptance 122–142, 172–173; remediation 031–033 and reconciliation matrix. |
| Audit | Readable scoped history | PASS (REUSED) | Acceptance 143–146, 182; remediation 004, 009, 012–013, 041–045. |
| Subscription | Current state, packages, inactive filtering, purchase load | PASS | Current automated suites passed; real-Electron acceptance/remediation purchase evidence reused; no unnecessary order created. |
| Negative | Insufficient stock/readable Turkish/no UUID | PASS (REUSED) | Fresh backend HTTP coverage passed; remediation 020–022. |
| Negative | Unsaved guard and rapid customer double-submit | PASS | Current renderer suites passed; real-Electron remediation 002–009 reused. |
| Negative | Financial double-submit / cancelled effective totals | PASS | Current backend/renderer regressions passed; remediation 024–033 reused. |
| Reconciliation | Inventory, receivable, payable, treasury, audit, numbering | PASS (REUSED) | Remediation expected/actual reconciliation: stock 70 KG; customer 350 TL; producer 250 TL; cash 4,400 TL; bank 0 TL; no duplicate postings. |
| Tenant/security | Organization/branch scoping, roles, UUID/business number | PASS | Full suite includes branch-scope, authorization, JWT, numbering and tenant tests; no obvious static violation. |
| Tenant/security | Manual second-tenant isolation | NOT RUN | No authorized safe second-tenant credentials/data topology. |
| Artifacts | Historical acceptance integrity | PASS | `git diff --exit-code -- artifacts/e2e-acceptance` = 0; remediation previously rehashed all 182 PNGs with zero mismatch. |
| Cleanliness | Verification temporary helpers | PASS | The single temporary CDP helper was removed; historical evidence was not edited. |

Overall verdict: **READY WITH MINOR FINDINGS**
