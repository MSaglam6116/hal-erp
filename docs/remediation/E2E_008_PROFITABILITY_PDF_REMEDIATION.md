# E2E-008 — profitability PDF scrollbar

Severity: LOW. Final status: CLOSED. Candidate classification: `CONFIRMED_AND_CLOSED`.

## Confirmation and root cause

The original PDF observation was treated as a hypothesis. Fresh Product Profitability and Sales Profitability PDFs independently reproduced a visible horizontal scrollbar with thumb and arrow controls beneath the KPI strip. The scrollbar belongs to the summary, not the already print-adjusted report table.

`desktop/src/renderer/styles/app.css` defines a non-wrapping flex `.report-summary`, KPI minimum widths and responsive `overflow-x:auto` below1180px. That responsive rule applies at A4 paper width. Existing print rules clear overflow for table containers, but did not cover the summary. Screen-width print emulation alone is insufficient: the actual printToPDF paper layout reproduced the artifact even when the1600px emulated viewport did not have a scrollbar.

No financial calculation, authorization, report-data or export-data defect was established. The visible control reduces document quality; the before/after synthetic report values remain identical.

## Fix / files changed

Within the existing `@media print` rules only:

```css
.report-summary { overflow: visible !important; flex-wrap: wrap; }
.report-kpi { break-inside: avoid; }
```

KPIs reflow into static rows; all seven metrics remain visible. All ten business columns and the report row remain present in each report, including gross profit and margin. No scrollbar-hiding pseudo-selector, data truncation, column removal, global overflow rule or new dependency is used. The normal narrow-screen interactive summary still uses horizontal scrolling.

Production file: `desktop/src/renderer/styles/app.css`. Permanent regression: `desktop/tests/profitabilityPdf.test.cjs`. Backend, dependencies and migrations unchanged by this additional fix.

## Runtime evidence / method

Evidence root: `C:\Users\HALERPTest\HALERP-E2E-Remediation-Evidence\e008-pdf-review`.

The production ReportTablePage and its normal PDF preparation/export action were mounted in isolated hidden Electron44.4.0 with sandbox/contextIsolation enabled and Node integration disabled. Fixtures are read-only responses from the existing new synthetic localhost backend, not fabricated business database rows. Outbound HTTP requests from the renderer were blocked. The before probe used the exact seven-finding candidate's ASAR stylesheet; the after probe used the rebuilt ASAR stylesheet. Both use the application's unchanged shared `pdfOptions(true)` and actual webContents.printToPDF. Windows.Data.Pdf loaded and rasterized every generated page at1800px width. All four PDFs have one page and were viewed as rendered PNGs.

This is actual Electron PDF output and visual PDF verification. It is not a claim of a new HALERPTest installed native Save-dialog interaction. The seven original findings' actual installed report and binaries remain preserved separately. No installation under ASUS was performed for this PDF check.

| PDF | Bytes | SHA-256 | Viewed result |
|---|---:|---|---|
| before-products.pdf | 50732 | 40ac9b521cb4241e3751888b0ac9f25697fd9c292b7e7c345e323e09bc37a12f | Horizontal scrollbar printed |
| before-sales.pdf | 69916 | 6bd5ed7575783ac7ba9ff84ff4e8d5056b9f341478aabbd2158917b5b77a0d76 | Horizontal scrollbar printed |
| after-products.pdf | 48926 | 4b555f9d2e0d0c20c478cc9e1a7e0b235ba6e4dc6b5457959b7231e739a0f662 | Static wrapping summary, no scrollbar |
| after-sales.pdf | 68042 | 86eccf71f0465762a61328eaab001704f1316d23bd455b87a00ccf71ca69eee0 | Static wrapping summary, no scrollbar |

Rendered evidence: `before-products-page-1.png`, `before-sales-page-1.png`, `after-products-page-1.png`, `after-sales-page-1.png`. `manifest.json` records every file hash/size, runtime and artifact identities; `before-observations.json` / `after-observations.json` retain column, cell and KPI text. The after Product report shows quantity10KG, revenue100TL, known cost50TL, gross profit50TL, margin50%; Sales has the same monetary values and sale date2026-10-04. Headers, footer, chart and complete row remain visible. Original49 installed PNGs and four UI CSV exports are not overwritten or relabeled.

## Automated regression / build

The new mounted tests cover both real report components, each with seven KPIs and ten columns. They verify screen scrolling remains available, print overflow becomes visible, KPIs wrap within paper-width bounds without clipping, the last KPI/margin survives, every business column survives, and real PDFs are generated with production options. Both fail against the old CSS (`auto` instead of `visible`) and pass after the fix. Before-fix red run: three failures including the parent, intentional defect detection.

Focused final Node selections:55/55 presentation/report/date/document/PDF tests and11/11 packaged security contracts. Zero final failures, errors or skips. Existing standalone160-row PDF check still spills to four pages. SQL DATE and genuine timestamp report regressions remain green. Typecheck, production build and NSIS passed. No backend tests were rerun because this correction changes only print CSS.

Latest installer SHA-256: `b40192c6580fb15b5d5e02e4c1e9d4e23518a86b15fdf20e77d415878d958959`.

Latest ASAR SHA-256: `bf85e372837fec0f96aa07d3b1d3b303859db88668428617c3ea23b9a22e62e7`.

Unchanged JAR SHA-256: `2829bb02971f741c9612c48783dd48b1421b1867fa2fcd46c04e6f0ce5a9fcef`.

Review build only: baseHEAD `eb1a2cc90b71bbcee48e1a2ac0753ecfd6c0da53`, dirty worktree, source fingerprint `ca4635cf7185e1be07ce2537cf17b9eb83b8a2265ba98b94f6ba962fc87ced48`. Electron44.4.0 / Node24.21.0 / Undici7.29.1 unchanged. ASAR inventory, renderer isolation and custom protocol checks pass. A clean release rebuild/certification remains separate; no production-ready claim.

## Safety and remaining limits

No source changes beyond the authorized print fix/test/docs. No real data, provider traffic, external databases, migrations or dependency changes. No PowerShell execution-policy change. Temporary mounted probes and files are ignored; raw PDF/PNG evidence remains outside the repository. No commit or push. `PRODUCTION_RELEASE_GATE = NOT_READY`.
