# RR19-N01 — report calendar-date remediation

Baseline: clean `develop`, commit `e8743ecd60fbe738738dede089a74e04bfe7f253`.
Changes remain uncommitted for review. This record closes only RR19-N01, not RR-19.

## Independently reproduced failure

With the JVM in `Europe/Istanbul` and disposable PostgreSQL 17 sessions in `UTC`,
a committed synthetic sale returned `2026-10-01` through the Sale API but
`2026-09-30T21:00:00.000Z` through the report API. The same failure occurred for
goods-receipt dates. Before changing production code, the six regression cases
(five sale dates and one receipt date) failed at the expected date assertion.

SQL `sale_date` is DATE (V7); `receipt_date` is DATE (V4); financial business dates
are DATE (V9); risk validity dates are DATE (V23). PostgreSQL JDBC/Spring's generic
row mapper returns `java.sql.Date` for these columns. Both report services passed
those objects through generic `Map<String,Object>` rows into Jackson, which
serialized their epoch-millisecond representation as timestamps. The desktop's
`String(value)` correctly displayed the received value, reproducing the defect.
CSV uses `String.valueOf` server-side; it was not independently shown to have the
old timestamp defect, but its date contract is now covered by real API tests.
PDF uses the mounted report table, so its print source inherited the JSON defect.

The initial test setup exposed JDBC's connection-timezone initialization from the
JVM. A test-only Hikari `SET TIME ZONE 'UTC'` initialization now establishes and
asserts the requested database-session environment. No production timezone or
database configuration changed.

## Fix and scope

`ReportRowValues` normalizes `java.sql.Date` through `toLocalDate().toString()` and
`LocalDate` through `toString()`, yielding canonical ISO calendar-date strings.
Normalization runs immediately after JDBC row/summary retrieval in
`AdvancedReportService` and `ProfitabilityReportService`.

The helper uses actual value types, not column-name inference. It copies the map
without modifying the JDBC result, preserves column order and nulls, and leaves
`Timestamp`, `LocalDateTime`, `OffsetDateTime`, `Instant`, legacy instant-valued
`java.util.Date`, BigDecimal, UUID, counts and booleans unchanged. No SQL filters,
calculations, transaction boundaries, frontend production code, global Jackson
settings or migrations changed.

Confirmed sibling projections covered by the same correction:

| Report | Calendar-date projection |
| --- | --- |
| Sales | `sales.sale_date` → `saleDate` (original finding) |
| Goods receipts | `goods_receipts.receipt_date` → `receiptDate` |
| Customer collections | `customer_collections.collection_date` → `transactionDate` |
| Producer payments | `producer_payments.payment_date` → `transactionDate` |
| Customer risk | `customer_risk_profiles.valid_from`, `valid_to` → `validFrom`, `validTo` |
| Sale profitability | `sales.sale_date` → `saleDate` |

No settlement or document-issue DATE projection exists in these generic report
queries. Other report aggregates without projected calendar dates retain their
existing value types.

## PostgreSQL and API evidence

`ReportBusinessDatePostgresTests` uses the existing fail-closed disposable
Testcontainers PostgreSQL boundary. It asserts PostgreSQL 17, database identity,
UTC connection timezone and OSIV disabled. Supported platform catalog/provisioning
services create and commit the synthetic tenant. Authenticated MVC calls then
create/read business records through real controllers/services, JPA, JDBC and
Jackson. No ambient test transaction spans these calls.

| JVM | PostgreSQL session | Dates tested | Sale API / report API / CSV | Date filter | Timestamp |
| --- | --- | --- | --- | --- | --- |
| Europe/Istanbul | UTC | 2026-10-01, 2026-01-01, 2026-03-29, 2026-10-25, 2026-12-31 | Identical YYYY-MM-DD | Same day included; preceding day excluded | Preserved |
| UTC | UTC | Same five dates | Identical YYYY-MM-DD | Same day included; preceding day excluded | Preserved |

The spring/JDBC/Jackson control proves the raw date is `java.sql.Date` and the raw
`createdAt` is `java.sql.Timestamp`. Report `createdAt` matches direct serialization
of that timestamp and retains its instant/time-of-day at the existing serializer's
millisecond precision. Typed unit tests additionally prove no conversion of Java
local timestamps, offset timestamps or instants into dates.

Each JVM executes seven PostgreSQL cases: five sale boundaries, receipt projection,
and a sibling-flow case. The sibling flow completes a real receipt and sale,
posts a collection/payment through a cash account, updates risk through the API,
and verifies the profitability/financial/risk report dates. There are no artificial
completed-sale or financial rows bypassing the domain services.

Commands from `backend` (only explicitly selected classes):

```text
mvn -o -Dtest=ReportRowValuesTests,AdvancedReportServiceTests,ProfitabilityReportServiceTests,ReportControllerTests,ProfitabilityReportControllerTests,ReportBusinessDatePostgresTests -DargLine=-Duser.timezone=Europe/Istanbul test
mvn -o -Dtest=ReportBusinessDatePostgresTests -DargLine=-Duser.timezone=UTC test
```

Final backend verification: **26/26 passed**, failures/errors/skips zero; **14
PostgreSQL case executions** across the two JVMs. The six pre-fix expected failures
are reproduction evidence, not failures in the final verification.

## Mounted desktop, CSV and PDF

`desktop/tests/reportResponseOwnership.test.cjs` retains all 30 existing scenarios
and adds four calendar-date scenarios plus real PDF generation. The real
ReportTablePage/ExportMenu run in a sandboxed, context-isolated Electron window with
Chromium timezone explicitly set to `Europe/Istanbul`; no frontend compensation is
applied. Five boundary dates and all sibling report date columns display unchanged.

For the local cross-boundary reproduction, the harness replayed the actual synthetic
PostgreSQL HTTP report/CSV output recorded by the Istanbul run:

```text
Sale API = 2026-10-01
Report API = 2026-10-01
Mounted ReportTablePage = 2026-10-01
CSV saved content = "2026-10-01"
PDF save/print source = 2026-10-01
desktopTimezone = Europe/Istanbul
apiEvidenceUsed = true
real PDF size = 44763 bytes
```

CSV is checked at the actual renderer save-call boundary, including unchanged
server CSV content. PDF is checked at the renderer save-call boundary and in print
media on the mounted report, then Chromium creates a real PDF from that page.
This verifies the printed source and PDF creation; it does not claim a separate
PDF binary-text extraction assertion or native Windows save-dialog acceptance.
The tests can also run independently in CI using synthetic ISO-date fixtures when
the optional local PostgreSQL replay files are absent.

Local ignored evidence:

```text
backend/target/rr19-date-red.log
backend/target/rr19-date-istanbul.log
backend/target/rr19-date-utc.log
backend/target/report-date-evidence/Europe-Istanbul/report.json
backend/target/report-date-evidence/Europe-Istanbul/report.csv
backend/target/report-date-evidence/UTC/report.json
desktop/out/rr19-report-mounted.log
desktop/out/report-date-evidence/report.pdf
```

Node 24.21.0 ran `--test tests/reportResponseOwnership.test.cjs`: **36/36 passed**
(35 scenarios plus the parent harness), failures/skips zero. Desktop typecheck
(`tsc --noEmit`) and production build (`electron-vite build`) passed. A sandbox
directory-access denial during the first production-build attempt was resolved
by running the same build with approved host access; no configuration change was
required. No new product finding was identified.

## Safety and remaining acceptance

Production files changed: 3 backend report files. Test files changed: 3 (two new
backend classes, one existing mounted desktop harness). Migration files changed: 0.
External database calls, provider calls and live customer data scans: 0. PostgreSQL
containers are disposable and cleaned after the test runs. No commit or push.

The old clean candidate remains historical evidence for the original defect; this
uncommitted fix does not make that installer/JAR a corrected clean release
candidate. This task verifies the current mounted renderer, not a newly installed
clean candidate. A new reviewed clean candidate and the relevant RR-19 installed
acceptance rerun remain necessary, as does business-timezone approval.

```text
RR19-N01 = CLOSED
RR19_N01_REMEDIATION = PASS
RR19_TIMEZONE_ACCEPTANCE = PARTIAL
RR19_INSTALLATION_VERIFICATION = DEPLOYMENT_CONFIGURATION_REQUIRED
PRODUCTION_RELEASE_GATE = NOT_READY
```

Provider/regulatory certification, live historical reconciliation, hosted CI,
RR-10/RR-11 and RR-20 retain their separate unsatisfied requirements.
