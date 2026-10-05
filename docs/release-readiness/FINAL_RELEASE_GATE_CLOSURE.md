# HAL ERP master production release gate closure

Assessment date: **2026-10-05**, Europe/Istanbul. `SOURCE_HEAD = 3f85baf3e8535420f6807ec9b5bd845847d98543`; branch `develop`; initial worktree clean; HEAD equalled `origin/develop` after fetch. **PRODUCTION_RELEASE_GATE = NOT_READY. CONFIRMED_REMAINING_PRODUCT_DEFECTS = 0.**

## Authority, scope and completed execution

This document is the current consolidated gate record. Older Phase 6 CSV/text checkpoints retain historical evidence, but their statements that installed clean-profile acceptance or E2E remediation are unverified are superseded by [clean-profile acceptance](rr19/RR19_CLEAN_PROFILE_ACCEPTANCE.md), [full installed E2E](e2e/HAL_ERP_FULL_E2E_VISUAL_ACCEPTANCE.md), [E2E-001..007 remediation](../remediation/E2E_FINDINGS_001_007_REMEDIATION.md), [E2E-008 remediation](../remediation/E2E_008_PROFITABILITY_PDF_REMEDIATION.md), and [RC-01](rc01/RC01_CLEAN_FINAL_CANDIDATE.md). ZIP-F01..F04, RR19-N01, E2E-001..008 and product development remain CLOSED. RR10/RR11 development remains closed with environment limitation; official-script release acceptance remains outstanding. No new product defect was found.

RC-01 is **CLOSED, excluded from all open-gate counts**. The only committed delta from candidate source `2bf518cdcf88e9e604de51e452d0565f2be3c6dd` to assessment HEAD is its evidence document. No application, test, dependency, migration, workflow or build input changed. RC-01 was not rebuilt. Its retained JAR, installer and ASAR were independently rehashed and matched:

| Artifact | SHA-256 |
| --- | --- |
| JAR | `99cea4bece9f0f1928d6adaf9250f607afde4c39e9907dd16840888a6ece0778` |
| Installer | `97539b4a09934c2d023ebe9a7b52a39a6e27d29ab29d0acdf8886ae301601524` |
| ASAR | `9fe2b8860205a674dc5c93e6df837768c7f15eed70989aaf5fa2236a0804ac41` |

Retained artifacts and write-once record: `desktop/release/rc01-20261005-2bf518c/RC01_CANDIDATE.json`. Runtime remains Electron 44.4.0 / Node 24.21.0 / Undici 7.29.1. The candidate remains unsigned; signing is DEP-05, not an RC-01 failure.

New local evidence is retained outside the tracked diff under `desktop/release/gate-closure-3f85baf-20261005/`. The authoritative-input manifest records 76 tracked input-document hashes before this new document. Supporting source was inspected for CORS, authentication/source-address handling, production configuration, persistent storage, logging/support redaction, encryption inputs, provider gates, migrations, installer configuration and CI. No real environment-variable values or production credentials were read.

| Actual operation | Result / limit |
| --- | --- |
| `mvn -o "-Dtest=ProductionConfigurationSafetyTests,CorsPropertiesTests" test` | **9/9 PASS**, 0 failures/errors/skips; offline configuration/CORS processor tests only; no Spring startup, DB or provider |
| `node --test scripts/tests/backupRestoreContract.test.cjs` | **12/12 PASS**; source/retention models, not official script execution |
| `node scripts/reconciliation/tests/historicalReconciliationSql.test.cjs` | PASS; 28 read-only sections, 7 definite / 21 potential candidates; no SQL connection |
| `node scripts/tests/phase5CertificationMatrix.test.cjs` | PASS; 86 rows, 17 synthetic fixtures and contract-marker/default-off checks |
| `node scripts/tests/phase6ReleaseGate.test.cjs` | PASS; historical 21-gate/76-scenario register and 65 unresolved transport blockers validated; not a new UAT run |
| `node --test scripts/tests/wave3Contracts.test.cjs` | **7/7 PASS**; deployment/provisioning/storage/CI source contracts |
| PowerShell AST parsing | Official backup, restore, fake harness and support collector: **0 parse errors**; no script body executed |
| Normal PowerShell child policy | Windows PowerShell **5.1.26100.9444**, effective **Restricted**; all policy scopes Undefined |
| Audit exact unchanged graph | Full: total 1 / HIGH 1 / CRITICAL-MODERATE-LOW 0, exit 1. Production: total 0, exit 0 |
| ASAR / dependency inspection | Six expected application files; no runtime node_modules/http-cache-semantics; lock equals RC-01 lock; one build-only 4.2.0 copy |
| Authenticode inspection | RC-01 installer **NotSigned**; no signing identity used or certificate store secrets inspected |
| CI retrieval | No `gh` command/authenticated CI connector available; unauthenticated read-only current-HEAD GitHub Actions query returned **HTTP 404**. No run evidence obtained; not proof of CI failure or of no run |
| Tracked-file secret-marker scan | No private-key, AWS access-ID or GitHub-token marker matches; only paths/counts retained. Limited supporting scan, not a comprehensive guarantee that arbitrary secrets cannot exist |
| Docker inventory | Existing RR19 and E2E-remediation containers running; original visual container stopped. All untouched; no DB connection or new container |

The automation shell itself inherited Process `Bypass`; **it was not used to run any .ps1 workflow**. A child was launched without the inherited `PSExecutionPolicyPreference` override, with no `-ExecutionPolicy` argument, to read normal policy and parse source only. No system/user/group policy was changed. `pg_dump`, `pg_restore`, `psql` and `gh` were not resolved on current PATH. Their availability on an approved future host must be established.

Existing unchanged runtime evidence is reused rather than repeated: 37 disposable PostgreSQL reconciliation tests in [Wave 3](../remediation/A_TO_Z_WAVE3_REMEDIATION.md), raw PostgreSQL restore evidence in [Phase 4](PHASE4_BACKUP_RESTORE_VALIDATION.md), customer-risk fixed-clock/runtime and report-date evidence in [ZIP remediation](../remediation/ZIP_INDEPENDENT_F01_F04_REMEDIATION.md) / [RR19-N01](../remediation/RR19_N01_REPORT_DATE_REMEDIATION.md), and installed acceptance. Raw restore and source contracts do not close official-script certification.

## Master gate table

`READY_FOR_*` means the procedure/evidence request is prepared; it is **not PASS or closure**. Owners are accountable roles to assign, not newly inferred approvals. Every row except SEC-01 blocks the presently unwaived production scope. RR13/RR16/RR17/RR20 are blocked by prerequisite gates as well as execution authority. The CI-01-only follow-up below supersedes its original environment classification; the other gate assessments remain unchanged.

| ID | TITLE | PREVIOUS_STATUS | ACTION_PERFORMED | EVIDENCE | FINAL_STATUS | REMAINING_DEPENDENCY | OWNER | BLOCKS_PRODUCTION |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| DEP-01 | Service identity / storage ACLs | DEPLOYMENT_CONFIGURATION_REQUIRED | Inspected storage/permission contract; prepared resource matrix and verification commands | Installation; local deployment contracts; DEP runbook below | READY_FOR_DEPLOYMENT_VALIDATION | Approved host, named service/backup identities, applied and tested ACLs | Operations / security | YES |
| DEP-02 | TLS / DNS / certificates / CORS | DEPLOYMENT_CONFIGURATION_REQUIRED | Executed CORS tests; prepared ingress/trust/renewal acceptance | 6 CORS tests; SecurityConfig; network runbook | READY_FOR_DEPLOYMENT_VALIDATION | Approved hostname, ingress, CA chain, renewal owner and real desktop HTTPS validation | Operations / network security | YES |
| DEP-03 | Logging ownership / retention | DEPLOYMENT_CONFIGURATION_REQUIRED | Verified rolling policy/support-source protections; prepared rotation/handling drill | application-prod.yaml; SUPPORT; AST/contracts | READY_FOR_DEPLOYMENT_VALIDATION | Persistent log destination, named readers/owner, retention acceptance, runtime rotation and alert evidence | Operations / support / compliance | YES |
| DEP-04 | Backup topology | DEPLOYMENT_CONFIGURATION_REQUIRED | Defined DB + media + receipt recovery set and quiescence/manifest procedure | BACKUP_RESTORE; storage runbook; 12 source checks | READY_FOR_DEPLOYMENT_VALIDATION | Approved RPO/RTO, schedule, off-host failure domain, key recovery, monitor and recovery drill | Operations / data owner | YES |
| DEP-05 | Authenticode / distribution | DEPLOYMENT_CONFIGURATION_REQUIRED | Verified unsigned artifact; prepared approved-identity signing/derived provenance order | NotSigned; locked builder signing options; signing runbook | READY_FOR_DEPLOYMENT_VALIDATION | Approved certificate/key custodian/TSA and signed-distribution evidence | Release security / signing custodian | YES |
| DEP-06 | Deployed timezone acceptance | DEPLOYMENT_CONFIGURATION_REQUIRED | Reused closed fixed-clock/date tests; prepared host/session/UI observations | ZIP-F04; RR19-N01; timezone runbook | READY_FOR_DEPLOYMENT_VALIDATION | DEC-04 approval plus JVM/DB/desktop deployment observations | Operations / domain owner | YES |
| RR18 | Business / compliance operating policies | BUSINESS_DECISION_REQUIRED | Reconciled 72 business questions; grouped approvals, superseded portions and optional enhancements | Decision matrix below; Stage12 register; EINV-041 / HKS-R020 | READY_FOR_OWNER_APPROVAL | Accountable signed operating/release-scope decisions | Product / finance / compliance owners | YES |
| DEC-01 | Service wrapper / supervision | BUSINESS_DECISION_REQUIRED | Compared managed host vs Windows wrapper; preferred Windows procedure prepared | INSTALLATION; wrapper runbook | READY_FOR_OWNER_APPROVAL | Select/pin wrapper or managed host and approve recovery policy; then host acceptance | Hosting / operations owner | YES |
| DEC-02 | Production secret custody | BUSINESS_DECISION_REQUIRED | Inventoried input categories; limited marker scan; prepared custody/rotation/DR matrix | Production placeholders; key providers; custody runbook | READY_FOR_OWNER_APPROVAL | Named custodian, approved vault/injection/access/DR policy; no real secret created | Security / operations owner | YES |
| DEC-03 | Proxy / trusted forwarding topology | BUSINESS_DECISION_REQUIRED | Verified servlet address use/single-instance limiter; proposed constrained topology | AuthController / LoginAttemptLimiter; proxy runbook | READY_FOR_OWNER_APPROVAL | Exact proxy/hop trust, ingress isolation and deployed spoofing/client-isolation acceptance | Hosting / security owner | YES |
| DEC-04 | Business timezone approval | BUSINESS_DECISION_REQUIRED | Prepared explicit calendar/instant approval record | CustomerRiskBusinessDate; SubscriptionPeriod; date evidence | READY_FOR_OWNER_APPROVAL | Domain/finance sign-off on Istanbul calendar and date meanings | Business / finance owner | YES |
| RR12 | Izibiz contract verification | DEFERRED_PROVIDER | Reconciled request/parser assumptions and required official material | Phase5 EINV rows; contract matrix below | READY_FOR_EXTERNAL_CERTIFICATION | Dated provider-authoritative WSDL/XSD/guide/status/idempotency material and integration sign-off | Izibiz integration owner / provider | YES |
| RR13 | E-document sandbox certification | DEFERRED_PROVIDER | Prepared synthetic cases, local expectations and evidence schema | Sandbox plan below; Phase5 EINV rows | BLOCKED_BY_PREREQUISITE | RR12, RR18 procedures, authorized sandbox/account and explicit traffic authorization | Provider integration / finance owner | YES |
| RR14 | HKS contract verification | DEFERRED_PROVIDER | Separated repository snapshots/local invariants from current authority | HKS contract matrix; Phase5 HKS provider rows | READY_FOR_EXTERNAL_CERTIFICATION | Current authority-issued endpoint/WSDL/XSD/status/retry/reconciliation sign-off | HKS integration owner / authority | YES |
| RR15 | Regulatory / legal verification | DEFERRED_REGULATORY | Prepared dated citation/mapping/rate/unit/retention sign-off | Phase5 HKS-R rows; legal record below | READY_FOR_EXTERNAL_CERTIFICATION | Qualified legal/regulatory owner plus authoritative effective material | Compliance / legal owner | YES |
| RR16 | HKS test certification | DEFERRED_PROVIDER | Prepared physical-binding, uncertainty and reconciliation cases | HKS sandbox plan below | BLOCKED_BY_PREREQUISITE | RR14/RR15/RR18, authorized test account and traffic authorization | HKS integration / compliance owner | YES |
| RR17 | Transport enablement | DEFERRED_PROVIDER | Verified five default-off gates; reconciled 65 unresolved transport rows | Phase5 matrix contract; enablement conditions below | BLOCKED_BY_PREREQUISITE | Resolve all blocking rows plus scoped owner enablement approval | Provider / compliance / operations owners | YES |
| RR07 | Historical / live reconciliation | DEFERRED_LIVE_DATA | Executed 28-section read-only contract; reused 37 fixture runtime tests | Phase3; SQL pack; authorized-data procedure | READY_FOR_AUTHORIZED_DATA_RUN | Approved exact data target, select-only role, resource budget, review owner | Data owner / DBA | YES |
| RR08 | V57 consignment provenance | DEFERRED_LIVE_DATA | Verified SAFE_PROVEN/AMBIGUOUS ancestry contract and prior runtime cases | Stage4:S4-C1; Wave3 37 tests | READY_FOR_AUTHORIZED_DATA_RUN | Authorized read-only target/run and inventory-owner disposition | Inventory owner / DBA | YES |
| RR09 | V58 HKS historical provenance | DEFERRED_LIVE_DATA | Verified LEGACY_UNKNOWN remains distinct from incoherence/proven evidence | Stage8:S8-C5; Phase3 | READY_FOR_AUTHORIZED_DATA_RUN | Authorized read-only run and compliance disposition; external evidence for unknowns | Compliance owner / DBA | YES |
| RR10 | Official backup acceptance | ENVIRONMENT_LIMITATION | Parsed official scripts; 12 source checks; normal Restricted policy confirmed | Normal-policy JSON; RR10/RR11 runbook | READY_FOR_DISPOSABLE_ENVIRONMENT | Approved normal-policy-compatible Windows host, PG17 clients and synthetic drill authorization | Windows security / release operations | YES |
| RR11 | Official restore acceptance | ENVIRONMENT_LIMITATION | Prepared distinct target/fingerprints/files/app/negative drill; raw evidence distinguished | Same source evidence; official-script runbook | READY_FOR_DISPOSABLE_ENVIRONMENT | RR10 successful recovery set and fresh approved target under same accepted policy | DBA / release operations | YES |
| RR19-UPGRADE | Upgrade / rollback | NOT_VERIFIED | Rehashed available old JAR; found no established previous signed installer pair; prepared drill | Artifact observations; upgrade runbook | READY_FOR_DISPOSABLE_ENVIRONMENT | Approved VM plus previous compatible pair, or explicit eligible fresh-install-only scope decision | Release / data owners | YES |
| RR19-SCOPE | Cross-scope installer incident | SAFE_REPRODUCTION_ENVIRONMENT_REQUIRED | Reconciled installer/source and parked evidence; prepared isolated collision matrix | RR19 historical/clean-profile docs; scope runbook | READY_FOR_DISPOSABLE_ENVIRONMENT | Disposable Windows VM/snapshots and separately authorized scope tests | Release / Windows test owner | YES |
| CI-01 | Hosted CI execution evidence | READY_FOR_DISPOSABLE_ENVIRONMENT | Rechecked clean synchronized HEAD, documentation-only equivalence to RC-01 and both job definitions; verified existing Git authentication, but no Actions retrieval client or retained run evidence | CI-01 follow-up below; unchanged workflow; Git diff and read-only tool checks | READY_FOR_AUTHENTICATED_CI_EVIDENCE | Owner retrieves existing successful backend and desktop-and-contracts hosted results for an accepted source SHA; no new run is authorized | Repository / CI owner | YES |
| RR20 | Final release smoke | DEFERRED_RUNTIME | Prepared signed-candidate bounded smoke and explicit prerequisite checklist | RR20 plan below; existing UAT/installed E2E reused | BLOCKED_BY_PREREQUISITE | All mandatory gates, exact signed distribution manifest and approved target | Release manager / authorized operators | YES |
| SEC-01 | Temporary dependency exception monitoring | APPROVED_TEMPORARY_EXCEPTION | Refreshed audits, graph and ASAR; preserved approved dates/scope | Audit JSON; candidate-security JSON; approved exception | MONITORING_REQUIRED | Review by 2026-11-03; invalidation/remediation or new approval before expiry | HAL ERP Technical Owner / HAL ERP Release Owner | NO while valid |

Counts after the CI-01 classification correction: **27 rows**; CLOSED this campaign **0**; owner approval **5**; deployment validation **6**; external certification **3**; authorized data run **3**; disposable environment **4**; authenticated CI evidence **1**; blocked by prerequisites **4**; monitoring **1**. Production blockers before **26**, after **26**. No gate requiring host, human, live-data or provider evidence was closed by writing a plan. Three prerequisite-blocked provider rows (RR13/RR16/RR17) join the three external-ready rows in the six external/provider/legal blocker total; RR20 is the separate final cross-gate blocker. RC-01 and the 65 nested transport rows are not double-counted.

## Completion evidence record — used for every gate

The executing owner must fill this record and retain sanitized supporting output outside Git. No template in this document is an approval or command authorization.

```text
Gate ID / subcase:
Accountable owner and executing operator:
Explicit authorization reference / date:
Target environment / host / scope (no credentials):
SOURCE_HEAD / candidate source / artifact hashes:
Prerequisites and approved settings revision (no secret values):
Start/end UTC / tool and server versions:
Exact command or UI steps / exit / observed result:
Expected result / pass criterion / actual:
Evidence files / SHA-256 / sanitized review:
Exceptions / rollback / cleanup result:
Decision: PASS / FAIL / BLOCKED
Approver and ISO date:
```

Runbook commands below are **future owner-execution instructions**, not operations executed in this campaign. Replace every placeholder, resolve paths, record the approved target and validate authorization first. Never paste production secrets into commands, documents or output. Native commands must have checked exit codes; unexpected output means stop, preserve evidence, and raise a separate defect/change request rather than weakening a check.

## Deployment packet — DEP-01..06

### DEP-01 least-privilege matrix and host acceptance

The repository requires a dedicated service identity, not LocalSystem or an interactive administrator. Proposed same-host Windows identity: `NT SERVICE\HALERPBackend`; an approved gMSA/restricted service account is an alternative where the host policy requires it. Account selection and creation remain owner actions. Separate deployment writer, backup reader and restore operator; no Everyone/Users write grants.

| Resource | Backend identity | Backup identity | Deployment / restore authority | Validation |
| --- | --- | --- | --- | --- |
| Java21 / versioned application JAR / wrapper | Read/execute; no write | None unless approved application retention | Deployment writer only | JAR hash correct; backend write attempt denied |
| Nonsecret configuration | Read only | Read only if included in approved recovery metadata | Configuration writer | No mutation by runtime identity |
| Secret tree / keyring | Read only | No direct access unless separate approved key-recovery role | Security/vault custodian | Unrelated user denied; no content displayed |
| PRODUCT_MEDIA_DIRECTORY | Modify including create/replace/remove in tenant subdirectories | Read/list | Restore operator Modify during recovery | Synthetic upload/replace/remove/download; traversal denied |
| SUBSCRIPTION_RECEIPT_DIRECTORY | Modify including order-directory operations | Read/list | Restore operator Modify during recovery | Supported synthetic receipt write/read/hash |
| SUPPORT_LOG_DIRECTORY and wrapper log directory | Modify, rotation/delete | Usually excluded from business backup; support readers Read | Log administrator | Rotation and access checks; no broad write/read exposure |
| Dedicated JVM/multipart temp | Modify/delete; bounded volume | None | Operations | Synthetic write/remove; capacity/alerts verified |
| Recovery-set destination | No routine write required | Modify approved new sets / matching retention | Restore operator Read, separately protected safety-backup write | Backup cannot alter application install; restore authority audited |
| Desktop userData/temp/export folder | Current standard desktop user only | Per-user config retention only if explicitly scoped | Current-user installer | No backend credentials; no other user's profile access |
| PostgreSQL | Approved TCP endpoint and scoped DB role; current startup role must support packaged Flyway migrations | Restricted dump role | Restore/DDL authority separate and approved | Connectivity/TLS/privileges under service identity; no superuser by convenience |

Example **authorized host only**, paths and identities assigned by owner; use absolute paths. Create new dedicated directories, never recursively replace ACLs on an existing shared root. Inspect/approve existing inheritance before applying:

```powershell
$AppRoot = '<approved versioned application directory>'
$ConfigRoot = '<approved nonsecret configuration directory>'
$MediaRoot = '<approved persistent media directory>'
$ReceiptRoot = '<approved persistent subscription receipt directory>'
$LogRoot = '<approved persistent logs directory>'
$TempRoot = '<approved bounded JVM temp directory>'
$ServicePrincipal = '<approved service principal>'
$BackupPrincipal = '<approved backup principal>'
icacls.exe $AppRoot /inheritance:r /grant:r "${ServicePrincipal}:(OI)(CI)RX" '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F'
if ($LASTEXITCODE -ne 0) { throw 'Application ACL failed' }
icacls.exe $ConfigRoot /inheritance:r /grant:r "${ServicePrincipal}:(OI)(CI)R" '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F'
if ($LASTEXITCODE -ne 0) { throw 'Configuration ACL failed' }
foreach ($root in @($MediaRoot,$ReceiptRoot,$LogRoot,$TempRoot)) {
  icacls.exe $root /inheritance:r /grant:r "${ServicePrincipal}:(OI)(CI)M" '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F'
  if ($LASTEXITCODE -ne 0) { throw 'ACL application failed' }
}
foreach ($root in @($MediaRoot,$ReceiptRoot)) {
  icacls.exe $root /grant:r "${BackupPrincipal}:(OI)(CI)RX"
  if ($LASTEXITCODE -ne 0) { throw 'Backup read grant failed' }
}
Get-Acl -LiteralPath $AppRoot,$ConfigRoot,$MediaRoot,$ReceiptRoot,$LogRoot,$TempRoot | Format-List Path,AccessToString
Get-CimInstance Win32_Service -Filter "Name='HALERPBackend'" | Select-Object Name,StartName,State
```

Add approved deployment/restore readers deliberately and separately restrict the secret tree. Removing inheritance does not remove pre-existing explicit broad grants: inspect the complete resulting ACL and have the authorized owner remove any unapproved grants before acceptance. Runtime under the selected identity must prove synthetic persistent writes, temporary cleanup, log rotation, denied application/config writes and denied access by an unrelated standard user. Application startup must validate V59/Hibernate and readiness; access-matrix review plus observed denials/writes closes DEP-01. No such host was approved or modified here.

### DEP-02 network, TLS and CORS

Source verified: renderer origin is `halerp://app`; backend rejects empty, wildcard and `null` CORS origins. Allowed API methods include GET/POST/PUT/PATCH/DELETE/OPTIONS; headers Authorization/Content-Type/Idempotency-Key; credentials false. Six processor tests passed. Packaged desktop accepts remote HTTPS and loopback HTTP only, rejecting credentials/query/fragment in its base URL. Backend prod does **not** itself provision TLS/DNS or pin a listener address.

Owner requirements: approved hostname and A/AAAA or approved load-balancer DNS mapping; no invented domain; publicly or enterprise-trusted chain that the clean Windows desktop trusts; matching SAN, validity and complete intermediates; TLS policy and renewal/expiry-alert owner; controlled HTTPS ingress with body/time limits covering supported uploads/documents. Bind backend to loopback for a same-host proxy, or an explicitly restricted private address for a separate trusted proxy; do not expose the Java port publicly. PostgreSQL access is limited to backend/backup/approved administration, with the deployment's DB TLS policy. No firewall/DNS/certificate changes were made.

Approved-target verification, without certificate-verification bypasses:

```powershell
$BackendHostname = '<approved hostname>'
$HttpsBase = 'https://<approved hostname>'
Resolve-DnsName -Name $BackendHostname
Test-NetConnection -ComputerName $BackendHostname -Port 443
curl.exe --fail-with-body --show-error --dump-header '<evidence headers path>' "$HttpsBase/actuator/health/readiness"
curl.exe -i -X OPTIONS "$HttpsBase/api/products" -H 'Origin: halerp://app' -H 'Access-Control-Request-Method: DELETE' -H 'Access-Control-Request-Headers: Authorization,Content-Type'
curl.exe -i -X OPTIONS "$HttpsBase/api/products" -H 'Origin: https://untrusted.invalid' -H 'Access-Control-Request-Method: DELETE'
curl.exe -i -X OPTIONS "$HttpsBase/api/products" -H 'Origin: null' -H 'Access-Control-Request-Method: POST'
Get-NetTCPConnection -State Listen -LocalPort <approved backend port> | Select-Object LocalAddress,LocalPort
```

Expected: DNS matches approved topology; TLS trust succeeds with no `-k`; readiness 200/UP; allowed preflight returns only exact `halerp://app`; untrusted/null origins fail and receive no approving allow-origin header. Independently test that the private Java port is unreachable from an untrusted network. Validate installed desktop startup/login/Diagnostics against the same HTTPS URL from a standard clean account; collect certificate subject/SAN/issuer/expiry/renewal evidence without private keys. Certificate expiry and renewal failure alerts require named ownership.

### DEP-03 logs and support handling

Existing prod policy: `hal-erp-backend.log`, daily + 20MB rotation, 30-day history, 1GB archive cap, startup cleanup. The active file, wrapper logs and other files add to that archive cap: provision/monitor the whole volume, not exactly 1GB. Default `./var/log` is relative; use an explicit persistent SUPPORT_LOG_DIRECTORY and controlled working directory. These are implemented bounds, not approved statutory retention.

Source support collector: presence booleans rather than environment values; at most five matching plain backend logs, 2,000 tail lines each; regex redaction for bearer/JWT/common credential keys and credential-bearing URLs. It is not a guarantee that arbitrary free text is safe. Desktop safe export was already exercised. The PowerShell collector itself remains policy-limited here; no script runtime/redaction PASS is inferred from AST inspection.

Owner execution: name operations owner/on-call, support readers and approved transfer channel; approve deletion/retention of logs and support ZIPs with compliance. On an approved synthetic host, record `(Get-Item -LiteralPath $LogRoot).FullName`, `Get-ChildItem -LiteralPath $LogRoot -Recurse -File | Select-Object FullName,Length,LastWriteTimeUtc`, and `Get-Acl -LiteralPath $LogRoot`. Exercise supported INFO activity and a separately bounded disposable rotation drill spanning size/day boundaries; prove archive retention and total cap. Run `& .\scripts\Collect-SupportBundle.ps1 -LogDirectory $LogRoot -OutputDirectory $SupportRoot -HealthUrl "$HttpsBase/actuator/health/readiness"` only under approved normal policy, inspect ZIP locally for synthetic credential canaries, and delete according to the approved support policy. No secrets/customer data in evidence. Poll readiness, disk capacity, rotation freshness and support retention through the owner's monitoring system; verify a synthetic alert reaches the named responder.

### DEP-04 complete recovery set and consistency

The supported database script uses PostgreSQL17 custom pg_dump, list/length/SHA-256 validation, matching JSON and guarded retention. It **does not archive filesystem roots**. [BACKUP_RESTORE](../production/BACKUP_RESTORE.md) documents separate media copy; [INSTALLATION](../production/INSTALLATION.md) additionally requires a separately verified subscription-receipt recovery procedure. This packet makes that existing requirement explicit, without inventing a new backup engine.

Recovery set: (1) DB dump + matching JSON, including business/security/Flyway/audit/DB-stored provider evidence; (2) complete PRODUCT_MEDIA_DIRECTORY; (3) complete SUBSCRIPTION_RECEIPT_DIRECTORY; (4) nonsecret deployment/schema/candidate metadata and a component/file SHA-256 manifest; (5) separately controlled recovery of every referenced provider credential/payload encryption key version and approved datasource/JWT recovery policy. Keys are not added in plaintext to the database/media archive. Logs are operational evidence, not a substitute for business backup; no additional goods-receipt filesystem root was established.

Consistency: announce maintenance; stop/block **all** business writers/workers; prove service stopped/readiness down and absence of competing application instances; capture canonical DB/file fingerprint; run official dump and copy both complete roots while still quiescent; publish the set only after every component validates. pg_dump's consistent DB snapshot alone does not make later filesystem copies atomic. Never copy live-changing files and claim a point-in-time recovery set. Resume only after a complete validated set is retained. Preserve an exact quiescence interval and recovery timestamp in the manifest.

Current documented schedule/retention: daily after business hours and before each release; 14-day local default; validated copy on access-controlled storage in a separate failure domain. **RPO and RTO are not approved/documented numerical business targets**; owner must supply them, reconcile schedule/retention with legal obligations and prove measured restore duration. A second directory on the same disk/host does not establish another failure domain. Prefer an owner-approved immutable/off-host copy with separate access credentials; this is a proposed control, not one demonstrated here.

Closure requires actual schedule/account/destination, off-host copy and restore evidence, key recovery, failed/late backup and capacity alert routing, RR10/RR11 results, approved RPO/RTO and recovery-set completeness. Missing receipt bytes/key versions cannot be accepted as a complete recovery set.

### DEP-05 signing and distribution ordering

No signing identity/configuration is established in tracked installer/CI configuration. Local RC-01 signature status is NotSigned. Signing remains a production requirement from INSTALLATION. Only an approved certificate/custodian/signing environment may execute the following; do not browse private keys, select an arbitrary certificate or put a PFX password in arguments.

Retain unsigned RC-01 unchanged. Produce a **separate signed distribution derivative**, preserving exact source and ASAR, rather than overwriting/rebuilding RC-01. Sign the HAL ERP app executable and generated uninstaller/installer with the approved identity; preserve/verify vendor executable signatures and the packaged elevation helper according to the approved distribution policy. JAR/ASAR are identified by hashes; Authenticode is not a JAR signing scheme.

The locked builder exposes `win.signtoolOptions.certificateSha1` and `rfc3161TimeStampServer`. An authorized signing pipeline can copy RC-01's win-unpacked payload to a new destination, sign that copy, and package using the existing locked builder:

```powershell
signtool.exe sign /sha1 $ApprovedCertificateThumbprint /fd SHA256 /tr $ApprovedTimestampURL /td SHA256 "$SignedUnpacked\HAL ERP.exe"
if ($LASTEXITCODE -ne 0) { throw 'Signing failed' }
npx --no-install electron-builder --win nsis --prepackaged $SignedUnpacked "-c.directories.output=$SignedOutput" "-c.win.signtoolOptions.certificateSha1=$ApprovedCertificateThumbprint" "-c.win.signtoolOptions.rfc3161TimeStampServer=$ApprovedTimestampURL" '-c.forceCodeSigning=true'
if ($LASTEXITCODE -ne 0) { throw 'Signed packaging failed' }
signtool.exe verify /pa /all /v '<new signed installer>'
Get-AuthenticodeSignature -LiteralPath '<new signed installer>','<signed app executable>','<installed signed uninstaller>' | Select-Object Status,SignerCertificate,TimeStamperCertificate
Get-FileHash -LiteralPath '<unchanged JAR>','<new signed installer>','<derived app.asar>' -Algorithm SHA256
```

Do not distribute if required identity/chain/timestamp verification fails; inspect uninstaller in the approved VM. Do not assume a builder message saying “signing” proves Valid. Signing/repackaging changes installer/executable bytes and hashes. ASAR/JAR should remain identical; any mismatch needs investigation before release. Record signing time, public certificate identity, timestamp, parent RC-01 manifest/hash, pre/post artifact hashes and verification outputs in a **new write-once signed-distribution record**.

For the official relative-path provenance tool, use a separate clean signing checkout of the exact RC-01 source with the exact input fingerprint. Place unchanged RC-01 JAR and the signed derivative at the normal artifact paths, preserve the original build receipt as parent build evidence, then use `artifactProvenance.cjs generate` into a **new manifest path** and `verify` from that checkout. Never forge clean state, change recorded timestamps or allow-dirty; if receipt/source identity does not match, stop. Explicitly label the record as a signed derivative of the original build, not a new backend build. Supplemental signed record includes ASAR/signature/parent evidence. RR20 uses these **post-signing** hashes. Publish through an approved HTTPS distribution channel with restricted publisher access and separately authenticated checksum/provenance verification.

Tool authority: [Microsoft SignTool](https://learn.microsoft.com/en-us/windows/win32/seccrypto/signtool); installed locked builder types. No signing or timestamp-service call was performed.

### DEP-06 and DEC-04 shared timezone evidence

Technical contract: shared Clock bean uses UTC instants; customer-risk business date explicitly uses injected Clock plus Europe/Istanbul and is bound into report/notification SQL. Subscription calendar periods use Europe/Istanbul. RR19-N01 keeps SQL DATE as `YYYY-MM-DD`, and genuine timestamps as timestamps. Existing fixed-clock UTC-DB tests cover Istanbul 23:30/00:30, validFrom/validTo inclusivity and expiry; they were not rerun. This is not deployed-host acceptance or owner approval.

After DEC-04 approval, record host `Get-TimeZone`, Java version and `java -XshowSettings:properties -version` filtered to `user.timezone` only; do not export all system properties. Record approved JVM `-Duser.timezone` and time-synchronization owner. With the approved DB connection run `SELECT current_setting('TimeZone'), now(), now() AT TIME ZONE 'Europe/Istanbul', current_date;` and inspect health/Diagnostics server time plus a synthetic persisted audit timestamp. A read query in a separate session does not prove the application's DB-session setting: verify that session through approved deployment telemetry/connection configuration as well. DB UTC is acceptable; risk/business date must remain explicit and independent of DB CURRENT_DATE.

On the deployed synthetic test tenant, observe natural boundary or an **existing approved fixed-clock test environment**; do not change production clocks or add a hidden clock override. Check customer/risk, sale enforcement, risk report and operational notification agreement before/after Istanbul midnight, DATE display/export unchanged, and timestamp offsets representing the same instant. Run installed desktop at the approved Windows timezone and record displayed/exported values. Store no customer data. Closure requires actual observations and owner acceptance, not the earlier source fix alone.

## Owner decision packet — DEC-01..04 and RR18

### DEC-01 preferred service supervision

For a Windows-hosted backend, the preferred **proposal** is an owner-approved, version-pinned stable WinSW 2.x wrapper with Java21, a versioned JAR, explicit working/temp/log roots, dedicated service identity and externally injected secrets. It fits the existing standalone JAR architecture without a new application dependency. If the selected managed hosting platform already provides supervision, use its approved manager instead; do not install a second wrapper. Direct SCM registration of java.exe and an interactive scheduled console are not equivalent service supervision.

The official [WinSW project](https://github.com/winsw/winsw) distinguishes stable 2.x and 3.x prereleases; validate XML/commands against the **selected version**, verify its origin/hash and have security approve it. No wrapper was downloaded or installed here. Proposed host-only XML skeleton, with no secrets:

```xml
<service>
  <id>HALERPBackend</id>
  <name>HAL ERP Backend</name>
  <executable>APPROVED_ABSOLUTE_JAVA21_PATH</executable>
  <arguments>-Duser.timezone=Europe/Istanbul -Djava.io.tmpdir="APPROVED_TEMP_PATH" -jar "APPROVED_VERSIONED_JAR_PATH"</arguments>
  <workingdirectory>APPROVED_WORKING_DIRECTORY</workingdirectory>
  <env name="SPRING_PROFILES_ACTIVE" value="prod" />
  <startmode>Automatic</startmode>
  <stoptimeout>60sec</stoptimeout>
  <onfailure action="restart" delay="30sec" />
  <onfailure action="restart" delay="60sec" />
  <onfailure action="none" />
  <logpath>APPROVED_WRAPPER_LOG_PATH</logpath>
  <log mode="roll-by-size"><sizeThreshold>20480</sizeThreshold><keepFiles>5</keepFiles></log>
</service>
```

These recovery/bounds values are proposals requiring owner approval. Set selected SCM identity before starting; never accept a wrapper's default LocalSystem identity. Supply approved nonsecret config and secrets through DEC-02 rather than XML credential literals. Omit Java `-Xrs`; prove the selected wrapper delivers graceful shutdown rather than assuming it. Existing Spring graceful shutdown has a 30-second phase timeout; proposed 60-second wrapper timeout is a margin, not proof of clean shutdown. [WinSW shutdown configuration](https://github.com/winsw/winsw/blob/v3/docs/xml-config-file.md) describes signal attempts and forced termination fallback; pinned-version host acceptance is mandatory.

Only after authorized service installation, from the protected wrapper directory:

```powershell
& '.\HALERPBackend.exe' install
sc.exe config HALERPBackend obj= 'NT SERVICE\HALERPBackend'
& '.\HALERPBackend.exe' start
& '.\HALERPBackend.exe' status
& '.\HALERPBackend.exe' stop
& '.\HALERPBackend.exe' start
& '.\HALERPBackend.exe' restart
sc.exe qc HALERPBackend
sc.exe qfailure HALERPBackend
# Uninstall only the task-created service after approved test cleanup:
& '.\HALERPBackend.exe' stop
& '.\HALERPBackend.exe' uninstall
```

Check every exit code. Acceptance: correct service identity; boot/start reaches readiness; normal stop logs graceful shutdown and leaves no JVM/listener; in-flight synthetic write either commits fully or rolls back; repeated stop/start preserves data; a VM-only crash exercises bounded restart/backoff and alerting; deliberate normal stop is not auto-restarted; logs remain bounded; uninstall removes only that service and preserves persistent storage. Unapproved production failures must not be injected. No current host runtime satisfies DEC-01 yet.

### DEC-02 custody, injection and key recovery

| Secret category / input names only | Custodian / access | Rotation and recovery decision |
| --- | --- | --- |
| DATABASE_USERNAME / DATABASE_PASSWORD; DATABASE_URL may reveal topology | DBA/security; backend and approved backup/restore identity only | Role/credential rotation, startup/Flyway privileges, rollback-safe credential handover |
| JWT_SECRET | Security; backend only | At least32 non-placeholder bytes; rotation invalidates current tokens; coordinated relogin and multi-instance policy |
| `halerp.hks.encryption.active-key-version`, `.keys.<version>` | Security; HKS cipher only | 32-byte Base64 key versions; preserve older versions until all dependent ciphertext/recovery sets retire |
| `halerp.hks.payload-encryption.active-key-version`, `.keys.<version>` | Security; HKS payload cipher only | Separate payload keyring; version-aware archival/recovery and retirement |
| `halerp.einvoice.encryption.active-key-version`, `.keys.<version>` | Security; e-document cipher only | Version-aware credential rotation/recovery; missing key fails closed |
| Provider usernames/passwords/session material | Authorized provider owner; encrypted DB credentials, ephemeral session use | Provider rotation plus local credential-generation/session invalidation; no tokens in evidence |
| Initial platform/provisioning/tenant bootstrap passwords | Authorized one-shot provisioning owner | Default-off switches; remove credentials/disable initializers after supported setup; no permanent shared bootstrap account |
| Signing key/certificate access | Signing custodian; separate approved signing host | No private key in repo, desktop or server app; expiry/renewal/revocation procedure |
| Backup storage credentials / DB tool password | Backup security owner; backup role only | Independent failure-domain access, restore approval, protected key DR |

No actual values were inspected or generated. Source supports external injection and has no built-in provider encryption key. Marker scan and production-placeholder tests provide limited supporting evidence; security owner must establish deployed custody and access.

Preferred proposal: deployment-owned vault/protected secret source with an approved agent that injects service-process environment or materializes a read-only ACL-protected configuration tree. Plain service XML, command-line arguments and repository .env files are excluded. A config tree can be supplied without application dependency changes using `SPRING_CONFIG_IMPORT=configtree:<approved absolute secret root>/`; files named DATABASE_PASSWORD/JWT_SECRET and full dotted key-provider property names supply existing inputs. Confirm binding with synthetic values on the approved host first. [Spring Boot external configuration](https://docs.spring.io/spring-boot/reference/features/external-config.html) supports config trees; it does not itself encrypt files, so OS/vault-at-rest/access protections require separate approval.

Keep a controlled working directory with no developer `.env` or `backend/.env`; document effective config/import precedence and provenance. Recovery evidence records key **version identifiers and vault recovery references**, never key contents. Rotation period, custodian, access reviewers and dual-control rules are owner decisions, not invented defaults. Missing key/secret, unauthorized identity, unintended developer-import or secret leakage must fail acceptance.

### DEC-03 recommended proxy contract

SOURCE VERIFIED: authentication passes servlet `getRemoteAddr()` to the in-memory limiter. Its documented supported topology is a single backend instance; a proxy may collapse source addresses unless approved forwarding is configured. No repository-specific trusted-proxy topology is selected. CORS is not an ingress trust boundary.

Preferred proposal: one existing approved TLS ingress, one backend, inaccessible private backend port; ingress strips untrusted Forwarded/X-Forwarded-* headers and writes the actual client chain/protocol/host; backend trusts **only exact approved ingress hops**. For a same-host proxy bind SERVER_ADDRESS=127.0.0.1. Choose explicit `SERVER_FORWARD_HEADERS_STRATEGY=native` only with the embedded Tomcat RemoteIpValve exact-hop policy; otherwise use NONE with an explicitly accepted proxy-address limiter/edge protection design. Do not set FRAMEWORK indiscriminately or trust every private-address proxy.

Tomcat native forwarding and internal-proxy configuration are documented in [Spring Boot webserver guidance](https://docs.spring.io/spring-boot/how-to/webserver.html). Proposed same-host `server.tomcat.remoteip.internal-proxies` regex: `127\.0\.0\.1|0:0:0:0:0:0:0:1|::1`; different topology requires its own exact regex/hop list and verification. Never use an empty trust regex or public direct listener merely to make forwarded tests pass.

Owner must select proxy product/host, ingress/DB firewall policy, body/time limits, source-address handling, edge throttling and whether future multiple instances are in scope. Validation on the approved synthetic host: normal HTTPS request is secure/correct host; forged Forwarded/X-Forwarded-For/X-Forwarded-Proto from an untrusted client is removed/ignored; direct backend access from outside fails; two synthetic client addresses do not share the address bucket when client-address isolation is claimed; per-account failures still throttle; malformed/oversized input is handled safely. Use controlled synthetic accounts and sanitized proxy access logs; no JWT/password headers in evidence. Log only validated address/protocol metadata. No deployed trust PASS was claimed here.

### DEC-04 one-page business-calendar approval record

```text
Decision ID: HAL-DEC-BUSINESS-CALENDAR
Proposed business timezone: Europe/Istanbul (IANA zone; not hard-coded +03:00)
Stored event timestamps: absolute instants; APIs retain timestamp semantics
Business DATE: literal calendar date; no conversion through Instant or viewer timezone
Customer-risk effectiveness: one explicit Istanbul business date across enforcement/report/notifications
Subscription periods: Istanbul calendar days/months with current month-end clipping
Posting/reference/cutoff/reversal dates: approve each domain's current meaning; do not infer all are identical
Reports/settlements: approve date-filter and monetary-period attribution; preserve RR19-N01
DB/session timezone: proposed UTC; must not decide customer-risk effectiveness
Desktop display timezone and labeling: owner-selected, recorded and validated
Proposed host/JVM zone: Europe/Istanbul; technical/business date remains explicit
Decision: PENDING_OWNER_APPROVAL
Business owner / finance owner:
Approved scope / exceptions:
ISO approval date / evidence reference:
```

Approve the semantics, not merely a Windows clock setting. DEP-06 supplies the deployed observations after this decision.

### RR18 consolidated operating-policy decisions

Each row requires an owner disposition **accept current semantics / require change before enabled release / explicitly exclude affected scope**. Recommendations are technical proposals only. None of the 72 Stage12 questions is automatically a confirmed defect or independently counted blocker. Optional feature preferences need not block release if the owner explicitly accepts current scope; unapproved mandatory operational/legal requirements do block affected release.

| Decision | OPTIONS | CURRENT_IMPLEMENTATION | RISK | RECOMMENDED DECISION IF TECHNICALLY JUSTIFIED | OWNER_APPROVAL_REQUIRED |
| --- | --- | --- | --- | --- | --- |
| EINV-041 uncertain-outcome owner | Named finance/compliance reconciliation queue; or exclude issuance scope | Uncertain remote truth is preserved; pending cancellation is not blindly repeated | Duplicate fiscal action / unresolved remote truth | Assign named owner, investigation evidence, escalation and before-retry remote reconciliation; no blind resend | YES: finance/compliance |
| HKS-R020 regulatory-review escalation | Named compliance review with escalation; or exclude regulated dispatch scope | NEEDS_REVIEW/REQUIRES_REVIEW uncertainty is retained | Unsupported legal conclusion or stranded case | Named reviewer, official-source requirement, resolution/audit reference and escalation deadline approved by owner | YES: compliance |
| OP-01 identity/security/admin policy | Accept stateless logout/activity semantics; or require stronger controls | Local logout; JWT validity/security-version rules; authorized org administration; active transition audits now present | Access/recovery expectations, duplicate party identity, sensitive notes | Explicitly accept current token model and nominate recovery/audit/free-text owners; do not infer duplicate-ID prohibition | YES: product/security |
| OP-02 enabled commercial/payment/provider scope | Named enabled modules/modes/payment labels; or explicit exclusions | Branch TRADER_ONLY/COMMISSION_AGENT_ONLY/MIXED; payment enum CASH/BANK_TRANSFER/CREDIT_CARD/OTHER represents methods, not gateway processing; additive org-wide rules | Operators assume unsupported gateway/intercompany/legal workflows | Publish supported scope and accounting meaning; providers remain off pending certification; no invented card processing | YES: product/finance |
| OP-03 amounts, allocation rounding, commission/deductions | Approve current per-portion policy; or specify residual-cent apportionment and incidence | Money uses BigDecimal/HALF_UP; settlement portions can round separately; sale-level commercial charges excluded from producer gross; imported unit cost now preserves4 decimals | .01 sale versus .02 portions example; deduction/rüsum incidence; high-value presentation limits | Finance approves cent allocation, commission/deduction precision, TRY/payment scope and numeric limits; legal owner approves statutory incidence separately | YES: finance/legal |
| OP-04 cancellation, reissue, compensation | Document conservative local reversals plus official reconciliation; or scoped change | Local financial/stock reversal; untouched-history guards; fiscal/HKS correction separate; settlement payable reversal does not reverse independent payment | Reissue/remote cancellation mismatch; operator expects history erasure | Separate local and legal actions; never delete/renumber successful remote history; establish authorized correction/reissue queue | YES: finance/compliance |
| OP-05 date/branch/stock attribution | Accept current dates/FIFO/account attribution; or specify domain changes | Posting instants and business dates have distinct meanings; transfer ancestry preserved; org-wide accounts/openings can have no branch attribution | Period/intercompany/FIFO interpretation | Approve meanings per domain and label reports accordingly; DEC-04 covers calendar | YES: finance/inventory |
| OP-06 historical activity/access | Preserve assigned historic reads/reversal rules; or explicit narrower rules | Modules differ on inactive producer/account/branch eligibility; tenant/branch authorization retained | Inability to review/correct old records versus unsafe new activity | State permitted historic read/reversal paths separately from new transaction eligibility; do not impose blanket activity denial | YES: product/operations |
| OP-07 drafts, claims and replay | Accept current draft/revision/replay rules; or require explicit enhancements | Draft last-save semantics are distinct from guarded transitions; stale settlement claims rejected; explicit recalculation; import idempotency batch+row; partial cancellation preserves committed chunks | Lost-response duplicate creation / assumption draft freezes terms | Approve explicit draft/recalculation/replay workflow and user responsibility; no auto-reimport or silently discarding committed chunks | YES: operations/finance |
| OP-08 master/catalog scope | Accept current inactive-option/unit-history rules; or request defined UX/domain extension | Current canonical master/catalog validation and explicit history guards; separate customer/producer roles | Retained inactive option blocks editing or unit expectation mismatch | Product owner dispositions precise catalog/master policy, without new uniqueness/schema assumptions | YES: product |
| OP-09 historic exports/report scope | Accept live labels/role-based current reports; or require snapshot/enrichment | Canonical numeric values preserved; business labels localized; SQL DATE fixed; some labels remain live master data | Expectation of legal historical snapshot in internal export | Distinguish internal report from fiscal evidence; approve snapshot/role/navigation requirements | YES: product/finance |
| OP-10 operator UX/support scope | Accept current tested screens/admin API/manual workflow; or require specific release-blocking feature | Full reachable-screen acceptance passed; enhancements/default tabs/discovery/KPI limits remain policy questions; support contact is not an approved operational channel | Optional feature mistaken for promised functionality; unresolved regulatory case without workflow | Explicit scope/availability/support-channel decision; optional enhancement backlog does not reopen product defects | YES: product/support; compliance for review workflow |
| OP-11 HKS conversion boundary | Approve provider-informed quantity/unit input contract; or require separately reviewed change | Local grouped conversion and provider boundaries retain their current contract; no new corruption confirmed | Official quantity/precision assumptions may differ | Resolve with RR14/RR15 and synthetic approved cases, not a guessed schema rule | YES: integration/compliance |

Stage12 traceability groups (all72 business keys must receive a recorded disposition; original wording remains in [final-questions.csv](../review-stage-12/final-questions.csv)):

| Decision | Original keys |
| --- | --- |
| OP-01 | S1-Q1,S1-Q2,S1-Q4,S2-Q2,S2-Q3,S9-Q8,S10-Q10 |
| OP-02 | S2-Q6,S3-Q5,S4-Q2,S4-Q3,S5-Q10,S8-Q2,S9-Q1,S9-Q4 |
| OP-03 | S2-Q1,S2-Q10,S3-Q3,S3-Q4,S5-Q4,S5-Q5,S5-Q7,S6-Q5,S7-Q1,S7-Q2,S7-Q3,S7-Q7,S8-Q10,S10-Q2 |
| OP-04 | S4-Q7,S6-Q3,S6-Q4,S7-Q6,S8-Q11,S10-Q6; also coordinate S5-Q1/S5-Q2 and legal/provider records |
| OP-05 | S4-Q4,S4-Q5,S6-Q1,S6-Q2,S10-Q1,S10-Q3 |
| OP-06 | S1-Q3,S3-Q2,S4-Q1,S4-Q6,S7-Q4,S8-Q12 |
| OP-07 | S3-Q1,S3-Q6,S4-Q8,S5-Q3,S5-Q6,S6-Q6,S6-Q7,S10-Q4 |
| OP-08 | S2-Q4,S2-Q5 |
| OP-09 | S3-Q7,S5-Q8,S10-Q7,S10-Q8 |
| OP-10 | S2-Q8,S4-Q9,S4-Q10,S5-Q9,S7-Q5,S8-Q13,S8-Q15,S10-Q5,S10-Q9,S10-Q11 |
| OP-11 | S3-Q9 |

Superseded portions: S2-Q3's missing activation audit is fixed by ZIP-F03; do not ask to approve an omission. S10-Q2's “2-decimal unit cost” description is superseded by OpeningUnitCostTests/current4-decimal validation; residual allocation/rounding approval remains. Customer-risk/UI/date and report-label defects are closed; optional UX questions remain questions. Supplied treasury-code portion of S2-Q8 was already resolved by V51; product default-page preference is optional. The other13 deployment,13 provider and5 primary legal questions are routed to this document's deployment/provider/legal gates, not forgotten or counted as product defects. Review [Stage12 external validation](../review-stage-12/EXTERNAL_VALIDATION.md) for compound items.

Approval record per row: decision ID, exact enabled scope/current behavior accepted or change/exclusion requested, accountable owner, risk/exception, implementation version, ISO date and review trigger. No owner decision was made in this campaign.

## External contract / certification packet — RR12..17

The authoritative row inventory remains [PHASE5_CERTIFICATION_MATRIX.csv](PHASE5_CERTIFICATION_MATRIX.csv): 86 rows /19 locally verified /67 unresolved. Unresolved transport blockers: **65**, comprising26 provider-documentation,19 sandbox,19 regulatory-source and1 live-certification rows. The other2 unresolved rows are the RR18 business decisions EINV-041/HKS-R020. Local row evidence is supporting evidence, not provider certification. No provider URL was requested or provider account used in this campaign.

### RR12 Izibiz contract material and verification matrix

Request dated, provider-authoritative **AuthenticationWS, EInvoiceWS and e-Archive WSDL/XSD**, integration/routing/status/error guide, sandbox/production endpoint and TLS/account onboarding material, session lifetime/renewal/rejection guarantees, duplicate/idempotency/timeout reconciliation contract, and cancellation/WEB_KEY semantics. Record issued version, issue/effective date, provider contact/authority and SHA-256 for each document. Repository fixtures are synthetic, not substitutes.

| Contract area | Current local contract / source | Official verification / pass criteria |
| --- | --- | --- |
| Authentication and session | Login; account UUID + credential generation + endpoint session isolation; TTL7h30; conditional one-refresh retry | Exact fields/namespaces/session lifetime; confirm auth rejection precedes business processing before accepting retry; EINV-001..006 |
| Receiver/routing | CheckUser wrapper, empty/single/multiple handling; registered -> EFATURA, otherwise EARSIV | Alias/multiple-user/empty semantics and actual taxpayer evidence; no guessed alias choice; EINV-007..010 |
| Send/schema | SendInvoice / ArchiveInvoiceExtended and strict SOAP1.1/operation wrappers | Every mandatory field/content/size/namespace/cardinality, UBL/XSD/account environment; EINV-011/012/015..017 |
| Document identifiers | ID/UUID correlation and response validation; archive WEB_KEY assumption | Authoritative identifier/status fields, optionality, permanent correlation, WEB_KEY requirement/sensitivity; no unrelated ID accepted |
| Status/query/document read | Operation-specific GetInvoiceStatus/GetInvoice/GetEArchiveInvoiceStatus; malformed/unknown evidence not success | Exact authoritative acceptance/rejection/intermediate/terminal codes, content identifiers and legal meaning |
| Issuance reservation/duplicates | Local sale-scoped reservation before send; owner-only dispatch | Provider duplicate/idempotency semantics, accepted reference lifetime and how to reconcile a lost response before retry |
| Archive cancellation | Claim token before CancelEArchiveInvoice; uncertain outcome stays CANCELLATION_PENDING | Allowed reasons/length/deadline, success/ERROR_TYPE/empty-body semantics, duplicate/retry and final status proof |
| Uncertain outcome / onboarding | Remote truth cannot be inferred locally; EINV-041 owner required | Official timeout/auth uncertainty inquiry path; live fiscal onboarding/production TLS authorization (EINV live row) and approved owner runbook |

Compare official material to current writer/parser/adapter/ports and all applicable EINV rows; record MATCH / MISMATCH / UNRESOLVED for each field and row. PASS requires approved versions/citations, no unexplained mismatch, signed integration-owner record and linkage to remaining sandbox cases. If official material conflicts with source, stop the affected case and raise a separate change request; do not relax a parser or invent tax fields in certification.

### RR13 exact authorized synthetic e-document sandbox plan

Prerequisites: RR12 contract approval, RR18 uncertain-outcome/cancellation/sender/content operating decisions, approved isolated HAL ERP test tenant/storage/DB/key custody, issued **sandbox** account and separately explicit traffic authorization. Production transports remain disabled. Any transport access used for certification must be separately authorized for the isolated sandbox and fixed approved test endpoints only; it does not satisfy RR17 production enablement.

Execute through supported UI/API under approved authentication, retaining operation IDs and local authoritative rereads; never inject fiscal rows or put bearer/session values in command lines. Local routes include `/api/einvoice/sales/{saleId}/routing-decision`, `/issue`, `/api/einvoice/submissions/{id}/refresh-status`, `/cancel-archive` and `/invoice`; complete requests follow their current DTOs. Do not call these routes in this campaign.

| Case | INPUT | EXPECTED LOCAL BEHAVIOR | EXPECTED PROVIDER EVIDENCE | PASS CRITERIA |
| --- | --- | --- | --- | --- |
| IZ-01 authentication/isolation | Authorized synthetic account; reuse then rotate/expire session | Correct account/generation scope; no cached old session after invalidation | Sanitized login/expiry/rejection correlation | Independent accounts/generations isolated; official TTL/renewal behavior matches |
| IZ-02 routing | Provider-issued sandbox registered and nonregistered taxpayer fixtures; documented alias case | Deterministic EFATURA/EARSIV or explicit ambiguous rejection | CheckUser identity/alias/status evidence | Only official correlated evidence controls routing |
| IZ-03 e-Fatura issuance | Completed synthetic sale + approved matching UBL ID/UUID/receiver/amount | One reservation/send; result bound to sale/document; audit retained | Accepted ID/UUID + authoritative status/reference | Remote/local identity and monetary content agree, one effective document |
| IZ-04 e-Archive issuance | Separate synthetic sale/UBL with approved archive properties | Correlated result and WEB_KEY handling | Archive acceptance/status/document reference | Mandatory evidence present; no malformed response promoted to success |
| IZ-05 status/document read | Exact references from IZ-03/04 | Correct state/content identity; unknown remains explicit | Provider authoritative final/intermediate status and content digest | No unrelated ID accepted; content/status agree |
| IZ-06 cancellation | Cancel only approved synthetic archive, valid approved reason | Claim-owner only; success/rejection/pending preserved correctly | Cancellation confirmation and independently queried state | Local cancelled only with approved conclusive remote evidence |
| IZ-07 explicit rejection | Provider-approved invalid synthetic case | Rejection recorded; no legal success or duplicate posting | Official error/status contract and query | Local rejected state reflects remote evidence |
| IZ-08 timeout/lost response | Provider-approved controlled network interruption in isolated environment | MAY_HAVE_BEEN_SENT/uncertain outcome retained; no blind resend/cancel | Provider inquiry proves whether processing occurred | Reconcile before any owner-authorized next action; no duplicated document |
| IZ-09 duplicate/idempotency | Approved repeated same business/document request plus concurrent-local reservation case | Single effective owner; no unrelated local mutation | Provider duplicate/idempotency response/reference | Remote/local effective count and identity reconcile |
| IZ-10 session rejection during operation | Provider-approved expired/rejected session | Refresh only under verified pre-processing rejection guarantee | Request processing/session evidence | No duplicate business processing across retry |

SANITIZATION REQUIREMENT for every case: remove credentials/tokens/session IDs/real tax-personal identity/full protected UBL/payloads; replace synthetic references consistently and preserve operation type, timestamp, certainty/status, identity-correlation result and digests. Keep authorized original provider evidence only in its approved secure evidence store; Git receives sanitized references/hash metadata. Each case has exit/outcome, source/candidate/config revision, local committed state before/after, official remote references/digests, owner review and cleanup. Any unexplained mismatch blocks RR13.

### RR14 HKS authoritative contract checklist

Local source/fixtures establish fail-closed request/parser semantics and immutable observations/bindings/provenance, not current provider authority. Historical repository WSDL/contract material and the Ministry replacement-endpoint discussion in `docs/integrations/HKS_CONTRACT_MATRIX.md` must be revalidated for the intended environment; endpoint history is not a new confirmed source defect or a transport authorization.

| Official material required | Compare to local implementation | Acceptance |
| --- | --- | --- |
| Current issued Bildirim/Genel/Urun endpoint/TLS/environment/account catalog | Repository transport endpoints, action catalog, account mode/credentials | Explicit approved endpoint/environment mapping and TLS/account evidence |
| Dated WSDL/XSD/schema and24-operation catalog | Namespaces, SOAP actions/wrappers, required/optional/nillable fields, cardinality, limits | Field-by-field MATCH; mismatches raised separately |
| Identifier/unit/precision reference | Künye/UniqueId/person/product/variety/quantity identities; local physical binding | No appendix source key mistaken for provider ID; conversions/scales authoritative |
| Success/rejection/pending/fault/status dictionary | Certainty-aware parser/status lifecycle | Only documented evidence establishes success; unknown stays unknown |
| Duplicate/idempotency/retry/auth guarantees | NOT_SENT/RESPONSE_RECEIVED/MAY_HAVE_BEEN_SENT and retry gates | Safe retry boundary explicitly verified; no automatic unsafe resend |
| Query/reconciliation/correction/cancellation/supersession guide | Immutable observation/binding/notification/assessment workflows | Authoritative retrieval/reference continuity and legally permitted correction sequence |

Reconcile every HKS_PROVIDER matrix row, retaining document version/date/SHA/citation and integration-owner sign-off. Locally satisfied7 HKS-provider rows do not close the18 external rows. No current authority material was fetched or provider called here.

### RR15 dated legal / regulatory sign-off

No legal approval is supplied by this packet. Seeded rates or names are not law. Obtain current authoritative mapping/rate/effective-date/quantity-unit/precision/rounding/base/exemption/deadline/correction/cancellation/audit-retention material for the intended Turkish business model; include applicable producer commission/deduction and fiscal-document obligations. Separate technical provider schema acceptance from regulatory meaning.

```text
Record: HAL-RR15-OFFICIAL-SOURCE-SIGNOFF
Jurisdiction / operating entity / enabled scopes / effective business dates:
Accountable qualified legal/regulatory reviewer:
Official issuing authority / document title / version / publication and effective dates:
Official citation/section / retained document SHA-256:
Matrix HKS-Rxxx / affected e-document or business policy IDs:
Mappings: workplace/location/product/variety/unit identities and conversion/scale
Rates/classifications/exemptions/base/rounding: explicit approved values and effective windows
Reporting deadlines / correction-cancellation-reissue rules:
Evidence/audit/payload/key/legal-document retention and access:
Current implementation comparison: MATCH / MISMATCH / UNKNOWN
Approved synthetic fixture inputs / expected legal result:
Decision / scope / exclusions / required separate code changes:
Reviewer signature or approved electronic sign-off / ISO date:
Next review trigger (law/provider/mapping/effective-date change):
```

Resolve all19 regulatory-source transport rows and route HKS-R020 to RR18. Stop affected feature release for unexplained disagreement. No inferred automatic rüsum deduction, rate change, deadline or retention period is approved.

### RR16 authorized HKS synthetic test plan

Blocked until RR14/RR15 and relevant RR18 decisions are approved and a provider-issued test account/explicit traffic authorization is supplied. Use isolated tenant, fresh synthetic receipt/lot/sale, approved product/unit/workplace mappings and supported local physical allocation. No production credentials, real shipments or direct row fabrication.

| Case | INPUT | EXPECTED LOCAL BEHAVIOR | EXPECTED PROVIDER EVIDENCE / PASS |
| --- | --- | --- | --- |
| HK-01 login/modes | Approved test account with known allowed modes | Account/tenant isolation, secure credential handling, expected denied operations | Official authentication and mode enforcement match |
| HK-02 references/workplace | Approved reference/person/workplace/product queries within documented limits | Bounded results; validated mapping/version; no ambiguous auto-approval | Authoritative IDs/fields/units match approved documents |
| HK-03 inbound observation | Synthetic provider test observation | Immutable observation/correlation and supported conversion | Returned künye/reference and content identity preserved |
| HK-04 sale notification | Actual completed synthetic sale item + real local lot allocation + approved mapping | Correct physical product/quantity/unit/binding; no stale source dispatch | Accepted provider reference and independently reconciled quantity/status |
| HK-05 success/reject/pending/fault | Provider-approved test cases | Certainty/status preserved; malformed/unknown never success | Official status/error code semantics match |
| HK-06 duplicate/retry/timeout | Controlled sandbox-only duplicates/interruption | No blind retry after possible send; NOT_SENT retries only as approved | Remote effective-operation count/reference reconciles before retry |
| HK-07 correction/cancel/supersede | Approved synthetic reference and legal procedure | Immutable history; explicit corrective/new lifecycle; audited owner | Official correction sequence/reference continuity and legal result agree |
| HK-08 race/ineligibility before send | Synthetic source becomes ineligible before authorized dispatch | Final eligibility/gate check prevents send; zero provider request for denied case | Transport evidence confirms no request for blocked source |
| HK-09 assessment provenance | Approved captured observation/binding/rate/date | Frozen evidence hash/input notification; no current mapping rewrite | Authoritative expected assessment and cited legal result match |

Apply RR13's sanitation and per-case evidence record; retain no raw credentials/protected provider payloads in Git. Close all8 HKS-provider sandbox rows only when every required operation and case has accepted evidence. No HKS test traffic was performed here.

### RR17 exact production enablement conditions

Source gates remain default off and were not changed:

- `HALERP_EINVOICE_TRANSPORT_ENABLED=false`.
- `HALERP_HKS_TRANSPORT_ENABLED=false`.
- `HALERP_HKS_WRITE_DISPATCH_ENABLED=false`.
- `HALERP_HKS_WRITE_SCHEDULING_ENABLED=false`.
- `halerp.hks.write.sale-dispatch-enabled=false` (HksWriteProperties default; no invented environment alias).

There is no new campaign backend/configuration. Existing synthetic runtime off-state evidence is reused; source defaults are **not** proof of an unspecified production host's effective settings.

Production enablement requires all65 blocking Phase5 rows accepted with row-level authoritative evidence; EINV-041/HKS-R020 operating ownership accepted; RR12..16 complete for affected features; legal/endpoint/account/key custody and service deployment approved; readiness/monitoring/recovery and uncertain-outcome operating procedure verified; explicit scoped operations/provider-owner enablement authorization. Record effective nonsecret gate booleans/endpoint environment and account mode/generation without key/credential/session values. Stage gate changes separately with a rollback-to-off plan, bounded queues and no blind replay. Local tests and a READ_WRITE account alone never authorize network writes. A transport-off launch exclusion requires an explicit release-scope decision; none is inferred here.

## Authorized historical-data packet — RR07..09

Scope: [Phase3 inventory](PHASE3_HISTORICAL_RECONCILIATION.md), `scripts/reconciliation/HistoricalReconciliationDetection.sql` and [Wave3 committed fixture results](../remediation/A_TO_Z_WAVE3_REMEDIATION.md). The source contract passed now; prior unchanged37 PostgreSQL17 tests prove all28 sections execute with a select-only role, permissions prevent writes/create/temp, whole-pack execution leaves table/sequence/schema fingerprints unchanged, and ancestry classifications handle conflicting scope/producers. These are not live results. No current DB, including existing RR19/E2E DBs, was contacted.

Before any live/historical run, require written authorization naming exact server/database/schema, snapshot/time window, tenant/data scope, reader, timeout/resource budget, sanitized output access and accountable review owner. DBA supplies a select-only role with no write/DDL/create-temp authority; do not obtain a writer account merely to run detection. A new empty release environment may satisfy the historical gate only through an explicit owner-approved no-legacy-data applicability record with evidence; not an inferred waiver.

Future read-only commands, using an approved libpq service definition/credential mechanism (no secret in arguments):

```powershell
$ReaderService = '<approved read-only libpq service alias>'
$ResultFile = '<approved protected evidence output file>'
psql.exe "service=$ReaderService" -X -v ON_ERROR_STOP=1 -c "SELECT current_database(),current_user,current_setting('transaction_read_only'); SELECT count(*) AS writable_tables FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='public' AND c.relkind IN ('r','p') AND has_table_privilege(current_user,c.oid,'INSERT,UPDATE,DELETE,TRUNCATE'); SELECT has_schema_privilege(current_user,'public','CREATE') AS can_create_schema_objects,has_database_privilege(current_user,current_database(),'TEMP') AS can_create_temp;"
if ($LASTEXITCODE -ne 0) { throw 'Reader preflight failed' }
# Proceed only if target is exactly authorized, transaction_read_only=on,
# writable_tables=0 and create/temp are false, with no privileged role membership.
psql.exe "service=$ReaderService" -X -v ON_ERROR_STOP=1 --single-transaction --echo-queries -f scripts/reconciliation/HistoricalReconciliationDetection.sql -o $ResultFile
if ($LASTEXITCODE -ne 0) { throw 'Read-only detection failed; no repair authorized' }
Get-FileHash -LiteralPath $ResultFile -Algorithm SHA256
```

The DBA must also inspect membership/DB CREATE rights and configure approved statement/lock timeout and connection resource limits. `--single-transaction` is not a substitute for a read-only role/default transaction setting. Review every result set against its `-- Finding:` section; retain all28 section outcomes/counts, including empty results, and preserve ambiguity/external-evidence buckets. Outputs may contain protected operational IDs and must remain access-controlled; never place live outputs in Git.

RR08 `Stage4:S4-C1`: bounded64-edge ancestry, cycle/depth/missing-source/scope/product/acquisition checks and exactly one proven terminal producer/receipt govern **SAFE_PROVEN**. Conflicting/incomplete chains remain AMBIGUOUS; a minimum UUID is not proof of unique provenance. Inventory owner records counts/evidence/disposition; no producer backfill SQL is generated or executed.

RR09 `Stage8:S8-C5`: both provenance fields null => **LEGACY_UNKNOWN**, valid linked pair => PROVEN, inconsistent pair/link => INCOHERENT. Missing historical input/hash is not replaced by a current notification or guessed hash. Compliance owner preserves unknowns or obtains separately authorized external evidence; no history rewrite.

PASS requires actual authorized target/reader checks, all applicable section outputs reviewed by owners and documented decisions/escalations. Unrepairable operator-intent/audit gaps are explicitly preserved; “safe” detection may support a later separately approved proposal, never an automatic repair. Candidate counts remain **LIVE_DATA_NOT_SCANNED** here.

## Official disposable backup/restore packet — RR10/RR11

Environment prerequisite remains unmet: normal Windows policy Restricted prevents `scripts/Backup-HalErp.ps1`, `Restore-HalErp.ps1` and the fake PowerShell harness. Use a separately approved Windows test host/VM whose **existing normal policy** permits the reviewed scripts; no Bypass/Unrestricted/RemoteSigned workaround or policy relaxation for a pass. Verify `Get-ExecutionPolicy -List`, effective policy, `$PSVersionTable`, and `Get-Command pg_dump,pg_restore,psql,createdb,dropdb`; all native clients/server must be PostgreSQL major17. Existing raw disposable restore passed historically but does not certify the scripts.

The [retained official-script attempts](rr10-rr11/RR10_RR11_BACKUP_RESTORE_CERTIFICATION.md) failed before either script body executed: `cannot be loaded because running scripts is disabled on this system`, `SecurityError`, `FullyQualifiedErrorId: UnauthorizedAccess`. The scripts are unsigned; no supported CMD/executable/alternate-shell wrapper was found. This campaign reconfirmed normal policy and parsed the files without repeating those blocked attempts. Neither raw commands nor AST checks replace script acceptance.

The supported scripts currently require DATABASE_PASSWORD in their process environment. The runbook's pgpass suggestion is not permission to omit it without adapting the deployment policy/implementation in a separate approved task. Inject only a synthetic test secret through the approved test process; do not place it in command-line arguments/logs or this repository.

### One acceptance sequence

1. Obtain explicit synthetic drill authorization and approved VM/paths. Snapshot VM; verify no unrelated installation/database. Run the existing fake harness under normal policy: `powershell.exe -NoLogo -NoProfile -NonInteractive -File scripts/tests/BackupRestore.Contract.Tests.ps1`; retain output/exit. This is RR10 preflight, not the full backup/media acceptance.
2. Create **two new isolated PostgreSQL17 containers** with fresh tmpfs/no reused data volumes and loopback-only dynamically assigned ports. Never reuse RR19/E2E or restore into source. Example owner-run construction:

   ```powershell
   $SourceName = '<unique approved disposable source container>'
   $TargetName = '<unique approved disposable target container>'
   # POSTGRES_PASSWORD is synthetic, supplied securely in this test process only.
   docker run --pull never --detach --name $SourceName --publish '127.0.0.1::5432' --mount 'type=tmpfs,destination=/var/lib/postgresql/data' --env POSTGRES_DB=rr10_source --env POSTGRES_USER=halerp_drill --env POSTGRES_PASSWORD postgres:17
   if ($LASTEXITCODE -ne 0) { throw 'Source creation failed' }
   docker run --pull never --detach --name $TargetName --publish '127.0.0.1::5432' --mount 'type=tmpfs,destination=/var/lib/postgresql/data' --env POSTGRES_DB=postgres --env POSTGRES_USER=halerp_drill --env POSTGRES_PASSWORD postgres:17
   if ($LASTEXITCODE -ne 0) { throw 'Target creation failed' }
   docker port $SourceName 5432/tcp
   docker port $TargetName 5432/tcp
   docker exec $SourceName pg_isready -U halerp_drill -d rr10_source
   docker exec $TargetName pg_isready -U halerp_drill -d postgres
   docker exec $SourceName psql -U halerp_drill -d rr10_source -Atc 'SHOW server_version;'
   ```

   Use an approved cached/verified17 image or separately authorized image acquisition, recording digest. Verify exact container IDs and endpoints before all operations. Do not start containers from these instructions on the owner workstation without the required authorization.
3. Start exact RC-01 JAR against only source, prod-like synthetic configuration, persistent **new** media/receipt/log/temp roots, providers/schedulers off, no developer .env imports. Use supported platform-admin/provisioning flow and synthetic tenant/user. Verify V59, Hibernate/Flyway validation, health/readiness. Supported UI/API creates organization/company/branch/user/customer/producer/product, completed receipt/consignment and lot, completed sale and natural inventory/current-account effects, one safe collection/settlement where supported, audits, product PNG and a local synthetic subscription payment receipt. Do not seed impossible financial states or contact billing/provider services.
4. Quiesce all writers as DEP-04 specifies. Record canonical counts/UUIDs/codes/statuses/money/quantities/balances/relationships/audits/Flyway history and all media/receipt relative paths/lengths/SHA-256. Generate PRE_BACKUP_FINGERPRINT with the deterministic procedure below. No app login/scheduled mutation after checkpoint until backup capture finishes.
5. Configure DATABASE_HOST=127.0.0.1, mapped source port, DATABASE_NAME=rr10_source, synthetic username/password and new BACKUP_DIRECTORY through protected process settings; record only presence/target, never password. Execute **official** `& .\scripts\Backup-HalErp.ps1 -BackupDirectory $BackupRoot`, with start/end/exit/log evidence. Require nonempty dump + matching JSON, successful native archive list, exact length/hash; no partial file success. Check:

   ```powershell
   pg_restore.exe --list $Archive
   if ($LASTEXITCODE -ne 0) { throw 'Archive invalid' }
   $metadata = Get-Content -LiteralPath ([IO.Path]::ChangeExtension($Archive,'.json')) -Raw | ConvertFrom-Json
   if ((Get-Item -LiteralPath $Archive).Length -ne $metadata.bytes) { throw 'Length mismatch' }
   if ((Get-FileHash -LiteralPath $Archive -Algorithm SHA256).Hash -cne $metadata.sha256.ToUpperInvariant()) { throw 'Hash mismatch' }
   robocopy.exe $SourceMedia $BackupMedia /E /COPY:DAT /DCOPY:DAT /R:2 /W:2
   if ($LASTEXITCODE -ge 8) { throw 'Media backup failed' }
   robocopy.exe $SourceReceipts $BackupReceipts /E /COPY:DAT /DCOPY:DAT /R:2 /W:2
   if ($LASTEXITCODE -ge 8) { throw 'Receipt backup failed' }
   ```

   Each copy destination is new and verified inside the authorized disposable backup root; do not mirror/delete. Assemble the complete DEP-04 component/hash manifest and compare backup file manifest to checkpoint. Missing filesystem component makes the recovery set invalid even though the DB script passed. Inspect metadata/content-handling for unintended plaintext test-secret leakage; sensitive DB dump is retained only in approved evidence storage.
6. Stop source app; keep source isolated. Target has only system objects and no target business database/schema; record proof with target pg_database/information_schema queries. Set restore datasource to the **distinct target** loopback port. Allocate a new empty target storage root; never restore over source paths. Recheck selected archive/metadata/component hashes before the destructive script boundary.
7. Execute official restore:

   ```powershell
   & .\scripts\Restore-HalErp.ps1 -BackupFile $Archive -TargetDatabase rr11_restore -Confirmation 'REPLACE:rr11_restore' -BackupDirectory $BackupRoot -ExpectedSchemaVersion 59 -AllowMissingTarget
   ```

   This59 is explicitly the selected V59 RC-01 recovery point, not a default for arbitrary backups. Capture exact exit/phase/logs; do not retry blindly. Copy the validated media and receipt recovery components into **fresh** target roots with checked Robocopy codes. No manual Flyway history edit, down migration, skipped failed object or second hidden restore.
8. Before starting the restored app or logging in, compute POST_RESTORE_FINGERPRINT and compare all defined DB rows/IDs/money/inventory/ledger/audit/Flyway/sequence and file manifest. Required equality with PRE. Keep any discrepancy and stop; do not normalize it away.
9. Start the same JAR against restored DB/storage with initialization/provider/worker toggles safely configured. Verify Hibernate/Flyway validation/V59, health/readiness UP. Supported UI/API login then organization/branch/customer/producer/product/lot/receipt/sale/report/account reads; download both representative included file types and compare bytes/hash. Only after fidelity check perform one **new** synthetic customer write and authoritative reread. Its extra rows/audits are explicitly outside PRE/POST comparison.
10. Safe negative cases use **copies** of valid backup/components and separate disposable targets: wrong case-sensitive confirmation/invalid identifier; missing archive/metadata; changed length/SHA/metadata; missing media/receipt component (operator recovery-set preflight must reject); wrong expected schema must report POST-RESTORE VALIDATION FAILURE and not auto-repeat; protected-input change at boundary/fake safety-backup failure according to the reviewed harness. Test an existing-target restore/safety-backup case only in a separately disposable target and preserve selected archive/metadata. Never use a real or unknown target as a negative test. The script cannot detect arbitrary wrong deployment choice or missing independent media by itself; explicit target/component preflight is mandatory.
11. Retain evidence and approved good recovery set. Stop/remove **only** recorded source/target containers/backends; verify IDs and absolute filesystem containment before deleting owned temp storage. Remove no other container/installation or sole retained backup.

### Deterministic recovery fingerprint procedure

Use quiescent source and untouched target, same schema/candidate and UTC output session. The following future **synthetic drill only** procedure selects every public table, including Flyway, business, financial, security, audit, provider and subscription rows. It also fingerprints the table inventory, sequence definitions and each sequence's logical `last_value/is_called` state. It generates one read-only selection file from source and uses that identical file for restored target. Empty tables remain represented by the inventory; an extra/missing table is not silently skipped. Owners must confirm that public is the complete application schema, as configured for this RC.

Run on the approved normal-policy-compatible test host only, with already authorized libpq service definitions for the two new disposable endpoints. No passwords are command-line arguments:

```powershell
$SourceService = '<approved synthetic source libpq alias>'
$TargetService = '<approved synthetic restored-target libpq alias>'
$SelectionPath = '<new absolute protected fingerprint SQL path>'
$PrePath = '<new absolute protected PRE canonical output path>'
$PostPath = '<new absolute protected POST canonical output path>'
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
# Approved test-process encoding only; no machine-wide settings changed.
$env:PGCLIENTENCODING = 'UTF8'
[Console]::OutputEncoding = $Utf8NoBom
$GenerateSql = @'
SELECT format('SELECT %L || to_jsonb(t)::text FROM %I.%I t ORDER BY (to_jsonb(t)::text) COLLATE "C";',
  n.nspname || '.' || c.relname || '|', n.nspname, c.relname)
FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
WHERE n.nspname='public' AND c.relkind IN ('r','p') ORDER BY c.relname COLLATE "C";
SELECT format('SELECT %L || jsonb_build_object(''last_value'',last_value,''is_called'',is_called)::text FROM %I.%I;',
  'sequence-state|' || n.nspname || '.' || c.relname || '|', n.nspname, c.relname)
FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
WHERE n.nspname='public' AND c.relkind='S' ORDER BY c.relname COLLATE "C";
'@
$Statements = @(psql.exe "service=$SourceService" -X -qAt -v ON_ERROR_STOP=1 -c $GenerateSql)
if ($LASTEXITCODE -ne 0 -or $Statements.Count -eq 0) { throw 'Selection generation failed' }
$Header = @'
BEGIN TRANSACTION READ ONLY;
SET LOCAL TIME ZONE 'UTC';
SELECT 'table-inventory|' || jsonb_build_object('schema',n.nspname,'table',c.relname,'kind',c.relkind)::text
FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
WHERE n.nspname='public' AND c.relkind IN ('r','p') ORDER BY c.relname COLLATE "C";
SELECT 'sequence-definition|' || jsonb_build_object('name',sequencename,'start',start_value,'min',min_value,'max',max_value,'increment',increment_by,'cycle',cycle,'cache',cache_size)::text
FROM pg_sequences WHERE schemaname='public' ORDER BY sequencename COLLATE "C";
'@
$Selection = $Header + "`n" + ($Statements -join "`n") + "`nROLLBACK;`n"
foreach ($path in @($SelectionPath,$PrePath,$PostPath)) {
  if (Test-Path -LiteralPath $path) { throw 'Evidence path already exists; retain it' }
}
[IO.File]::WriteAllText($SelectionPath,$Selection,$Utf8NoBom)
function Save-RecoveryFingerprint([string]$Service,[string]$OutputPath) {
  $Lines = @(psql.exe "service=$Service" -X -qAt -v ON_ERROR_STOP=1 -f $SelectionPath)
  if ($LASTEXITCODE -ne 0) { throw 'Fingerprint query failed; do not skip objects' }
  if (Test-Path -LiteralPath $OutputPath) { throw 'Checkpoint already exists' }
  [IO.File]::WriteAllText($OutputPath,($Lines -join "`n") + "`n",$Utf8NoBom)
}
# Step 4 only: after quiescence, before backup.
Save-RecoveryFingerprint -Service $SourceService -OutputPath $PrePath
Get-FileHash -LiteralPath $SelectionPath,$PrePath -Algorithm SHA256
```

After successful fresh restore, at step 8 **before target app startup/login**, use the retained variables/function and unchanged selection file:

```powershell
Save-RecoveryFingerprint -Service $TargetService -OutputPath $PostPath
Get-FileHash -LiteralPath $SelectionPath,$PrePath,$PostPath -Algorithm SHA256
if ((Get-FileHash -LiteralPath $PrePath).Hash -cne (Get-FileHash -LiteralPath $PostPath).Hash) {
  throw 'Restore fidelity mismatch'
}
```

Execute the PRE and POST capture separately at the specified checkpoints; preserve the selection file/hash between them. PostgreSQL command output must be captured with an explicitly verified UTF-8 client/console encoding on that host (for example approved process-only PGCLIENTENCODING=UTF8 and matching console decoding), then written UTF-8/no-BOM with LF separators. Sequence WAL `log_cnt` and physical OIDs/owner identities are intentionally excluded; logical counter/definition state is included. Persisted row timestamps and full rows are preserved. Exclude only runtime/process files and post-fidelity login/write events. Whole-row output contains synthetic security data and belongs in protected drill evidence, never Git.

File canonicalization: for each complete media/receipt tree, sort ordinal relative paths (root label + slash-normalized path), append byte length and SHA-256 separated consistently; hash UTF-8/no-BOM manifest. Reject escaping paths/reparse points before copy rather than following unrelated storage. Include zero/missing-file counts explicitly. Fingerprint record includes DB and file component hashes plus the selection-script hash and exact schema/sequence state. SQL rows/credentials from even the synthetic drill are not added to Git. Backup manifest/checkpoint are evidence, not a new production backup architecture.

RR10 closes only on executed official backup plus complete validated recovery set. RR11 closes only on executed official fresh restore, equal fingerprints/files, started app/read/downloads/new write and accepted safe negative behavior. Neither closes here.

## Installer/disposable environment packet

### RR19-UPGRADE artifact eligibility and drill

Current RC-01 is retained and verified. The historical certified JAR remains at backend/target with SHA-256 `d571bc54d9629b41e3dd188f26b0685afe67e91dcccc4783161c6aef229e5f83`; it was only hashed, not stopped/replaced. The root desktop/release installer hashes to `b40192c6580fb15b5d5e02e4c1e9d4e23518a86b15fdf20e77d415878d958959`, a dirty remediation review build, **not** the historical certified installer `593dbc93a130e7c453629a34d87148469bf1c37ef15845d89bd1cfa9e49b8a3d`. No complete previous eligible signed installer/JAR pair with accepted update compatibility was established from the inspected locations. Both current/historical described application versions are0.1.0; a same-version replacement must not be mislabeled distinct-version upgrade certification.

Owner supplies an exact compatible previous installer/JAR/provenance/schema pair and approves intended upgrade/version semantics. On an approved disposable Windows VM only:

1. Snapshot clean VM; record real standard user's whoami/profile, installer scope, hashes and signatures. Install previous package in its supported scope; run previous compatible backend on fresh PG17 with synthetic DB/media/receipts and providers off.
2. Create supported synthetic business records and files; fingerprint; execute validated complete pre-upgrade backup under RR10/RR11 policy; record key recovery and quiescence. Preserve all previous binaries.
3. Stop gracefully; deploy current approved JAR and **signed RC-01 derivative** without modifying data manually. Run approved migrations only; record expected V59, Hibernate/Flyway, readiness, versions. Install exact signed current-user update without elevation; verify registration/shortcuts/userData/API URL/session, read synthetic records/files and one new safe write.
4. Exercise approved binary rollback only if old binary is schema/data-compatible. Otherwise keep writes stopped, restore complete pre-upgrade DB/media/receipts/key recovery set into the approved disposable target, then redeploy previous exact pair. Never infer compatibility because version strings match or schemas are both59.
5. Compare checkpoint fingerprint before new writes; verify data A present and post-backup B absent for recovery rollback; startup/login/read/download/write and cleanup pass. Record downgrade installer behavior and uninstall ownership. Preserve logs/errors; no automatic Flyway clean/repair/down migration.

The owner may request an explicit **fresh-install/current-user-only/no-upgrade** release-scope exclusion for RR19-UPGRADE with distribution and customer eligibility controls. Only a named release-owner signed scope record can disposition that requirement; no waiver is inferred. It does not automatically waive RR19-SCOPE or claim rollback accepted.

### RR19-SCOPE minimal disposable-VM collision matrix

Parked incident remains **SAFE_REPRODUCTION_ENVIRONMENT_REQUIRED**. Current NSIS perMachine=false/default-current-user build is not proof that every All Users/collision path is safe. Do not reproduce on the owner workstation or touch its existing machine-wide registration.

Use separate VM snapshots and two real standard users plus an expressly authorized VM administrator for machine scope. Preserve exact installer versions/hashes and every initiating identity. Cases:

| Case | Initial state -> operation | Required evidence |
| --- | --- | --- |
| SC-01 | Clean VM -> current-user install/uninstall A | A HKCU/files/shortcuts; no HKLM/Program Files changes; retained userData intentional |
| SC-02 | Separate clean snapshot -> authorized machine-wide install/uninstall | HKLM32/64, Program Files, admin initiation, users' shortcut/config behavior; no unexpected HKCU ownership |
| SC-03 | Current-user A -> current-user upgrade A / launch B | Upgrade owns A only; B isolation and appData; prior/current identity/version |
| SC-04 | Machine-wide installed -> current-user install/upgrade A | No unintended uninstall/overwrite of machine install; clear ownership/scope prompts |
| SC-05 | Current-user A -> machine-wide install/upgrade | A files/data/registrations not silently claimed; admin operations confined to VM |
| SC-06 | Coexisting supported scopes -> uninstall each in both orders | Only matching files/registration/shortcuts removed; other scope remains functional; userData retention |
| SC-07 | Recorded incident-equivalent stale registration/collision state in resettable VM | Reproduce exact preconditions from retained incident evidence; preserve registry/file inventory and installer logs before cleanup |

Record `whoami`, USERPROFILE/LOCALAPPDATA/APPDATA, UAC/effective identity, exact invocation/scope/UninstallString, HKCU and HKLM32/64 app/uninstall ownership, selected directory, executable/ASAR hashes, shortcuts and retained user data. Inspect only HAL ERP keys; no broad registry cleanup. Restore VM snapshots between cases; no deletion outside owned synthetic paths. If actual wrong-owner removal/reproducible product failure is found, document separately and stop that case; no silent source fix. Cross-scope acceptance is not supplied by historical clean current-user acceptance.

### CI-01 authenticated existing-run evidence first — follow-up 2026-10-05

Workflow file `.github/workflows/critical-verification.yml`, display name **Critical verification**; jobs **backend** (ubuntu-latest, Java21, Docker/Testcontainers) and **desktop-and-contracts** (windows-latest, Node24.21.0). Push to develop/main and PR trigger the workflow; manual dispatch exists but was not authorized/executed here. Job test selections, security permissions, package/provenance ordering and source files passed local contracts. Local pass is not hosted CI evidence.

Follow-up baseline: `CURRENT_HEAD = a2131b01c526b4257bb938d00c06946faa6096d2`, clean `develop`, equal to `origin/develop` before and after read-only fetch. `RC01_SOURCE_HEAD = 2bf518cdcf88e9e604de51e452d0565f2be3c6dd`. The complete diff between those commits consists only of additions of this document and `rc01/RC01_CLEAN_FINAL_CANDIDATE.md`. **PRODUCTION_RELEVANT_DIFF_BETWEEN_HEADS = NO**: application, dependency, migration, test, build-script and workflow inputs are unchanged. No candidate rebuild is required.

Required hosted evidence certifies the RC-01 application source state. Prefer a run on current HEAD; a successful run on exact RC-01 source, or documentation-only intermediate `3f85baf3e8535420f6807ec9b5bd845847d98543`, also represents that same application/verification state when linked to the recorded full diff. Record the actual run SHA rather than relabeling it current HEAD. An older pre-remediation run is not accepted, and a PR merge or other SHA needs its own explicit input-equivalence verification.

No matching run IDs/URLs/job conclusions were found in tracked release/remediation evidence or retained local candidate/evidence JSON/logs. GitHub CLI was absent from PATH and the checked standard install locations; no connected Actions client or other configured CI provider was available. Existing Git Credential Manager 2.7.3 lists a registered GitHub account, and authenticated read-only `git fetch origin --prune` succeeded. Its GitHub commands are list/login/logout, not Actions queries. Thus Git authentication is available, but authenticated Actions retrieval is **not** available through the installed tools. No token/password was extracted or displayed and no authentication/configuration was changed. The earlier anonymous query's HTTP404 belongs to the preceding campaign and establishes neither a failed run nor absence of runs; it was not treated as current hosted evidence.

Both jobs remain **NOT_EVIDENCED**: run ID, URL, actual source SHA, conclusion/status and start/end time are unknown. The workflow intentionally has no artifact-upload step; if available, link hosted test/package/provenance step logs and their evidence identifiers without assuming CI artifacts match RC-01 byte for byte. **CI_01 = READY_FOR_AUTHENTICATED_CI_EVIDENCE**, not READY_FOR_DISPOSABLE_ENVIRONMENT. No workflow was triggered and no tests/builds were rerun.

Repository owner, using their already approved authenticated GitHub UI/CLI, first retrieves **existing** runs:

```powershell
gh auth status
gh run list --repo MSaglam6116/hal-erp --workflow critical-verification.yml --commit a2131b01c526b4257bb938d00c06946faa6096d2 --json databaseId,headSha,status,conclusion,url,workflowName,createdAt
# If no current-HEAD evidence exists, repeat the same read-only query for the
# two accepted equivalent source SHAs documented above; do not start a run.
gh api "repos/MSaglam6116/hal-erp/actions/runs/$RunId/jobs" --paginate --jq '.jobs[] | {name,status,conclusion,started_at,completed_at,html_url}'
gh run view $RunId --repo MSaglam6116/hal-erp --json headSha,status,conclusion,url,jobs
```

Smallest remaining action: the repository owner opens existing **Critical verification** runs in their authenticated GitHub Actions UI (no CLI installation is required), or uses an already approved authenticated CLI, and supplies run/job URLs and IDs, actual head SHA, completed/success conclusions, start/end times and relevant test/package/provenance step evidence for **both backend and desktop-and-contracts**. Require an accepted source SHA/workflow, no masked failure or unexpected skipped job. Retain sanitized metadata/log summaries and the documentation-only equivalence record. If a run exists, no trigger is needed. Only if authoritative lookup proves no qualifying run exists does a new run become necessary, requiring separate explicit authorization; none was given here. Classify runner/billing/network failures separately from product failures. A future changed application/verification state requires matching new evidence; documentation-only advancement does not itself require rebuilding RC-01.

### RR20 final signed-release smoke — not executed

Prerequisites: the other **25** unwaived blocking rows accepted, SEC-01 exception still valid, signed-distribution record and approved scope/host/user/data authorization. RR20 itself is the twenty-sixth blocker and closes only after its smoke succeeds. If owner excludes a feature/historical/update scope, its signed applicability decision and evidence must precede smoke; do not infer waivers. Current RC-01 hashes above are the **unsigned parent**, not the final signed installer identity.

Before execution fill: `FINAL_SIGNED_INSTALLER_SHA256`, signed app/uninstaller identity, JAR/ASAR hashes, signed provenance/parent record, approved deployment configuration revision, exact DB/storage/environment, standard Windows user, supported release scope and provider-off synthetic smoke policy. Verify signatures/hashes before installation; no stale package accepted.

Bounded smoke on the authorized production-like synthetic environment:

1. Deployed service starts under approved identity; no developer import; HTTPS/CORS/proxy/ACL/timezone configuration, FlywayV59/Hibernate, liveness/readiness/info and versions correct; health details minimal.
2. Install exact final signed current-user package under standard clean account; configured HTTPS target trusted, login/branch selection/Diagnostics/support export safe; no machine-wide changes in current-user scope.
3. Create/read one synthetic customer/producer/product/media; receipt completion -> expected lot/movement; completed sale -> stock and customer-account effect; safe collection -> treasury/account balance; audit/report visibility; current date/CSV/PDF output sensible. Authoritative rereads corroborate UI; no direct fabricated rows.
4. Provider-disabled/config-required local states correct; reuse accepted provider certification evidence separately. Synthetic smoke must not send fake fiscal/HKS business traffic to real providers. Any authorized provider validation is separate and precisely scoped.
5. Approved synthetic restart/outage recovery, service supervision, persistent file/download check and backup-monitor freshness; no database recreation. Post-restart data/auth behavior correct.
6. Current-user uninstall/reinstall behavior if included in signed acceptance scope; retain intentional userData. Record all pass/fail cases, screenshots/support hashes and sanitized logs; compare exact final signed artifact identities and cleanup only synthetic campaign state.

No196-screen rerun required. Existing full E2E/UAT demonstrates product coverage, not completion of the final host/signed/prerequisite smoke. Any new confirmed defect becomes a separately documented finding and blocks the affected gate; no source fix here. RR20 remains **BLOCKED_BY_PREREQUISITE**.

## SEC-01 monitoring and remaining dependencies

Fresh exact locked graph: full total1/HIGH1, only GHSA-ch52-4w7c-c8xp; production total0; installed4.2.0 build-only; no package/runtime import in retained ASAR; candidate artifact hashes unchanged. Approved [security exception](../release/SECURITY_EXCEPTION_GHSA_CH52_4W7C_C8XP.md) remains conditional. No dependency upgrade/suppression/new approval occurred. `RESIDUAL_BUILD_CHAIN_RISK = YES`; `DEPENDENCY_SECURITY_STATUS = PASS_WITH_APPROVED_TEMPORARY_EXCEPTION`, not an unconditional clean full audit.

**REVIEW_DUE = 2026-11-03. MAX_EXPIRATION = 2027-01-02.** Owner HAL ERP Technical Owner; approver HAL ERP Release Owner, as actually approved. Review at30 days; expire at90 days or earlier invalidation. Verified safe upstream fix, graph/package-lock/path material change, runtime inclusion/reachability, nonzero production audit, new HIGH root/CRITICAL, increased severity/impact or contradictory evidence invalidates/requires the documented response. Do not silently renew. A new review/approval or safe remediation is required before expiry. This row is monitoring rather than a present blocker only while all conditions remain true.

## Final reconciliation and next actions

No new source/test/dependency/migration/configuration changes or confirmed product defects. No DB connection (external or existing localhost), provider transport call, live data access, production secret creation, signing, service/ACL/firewall/DNS/certificate mutation, installer operation, hosted workflow trigger, policy bypass, commit or push. Ordinary network actions were Git fetch, npm registry audit, public read-only CI lookup and official tool documentation; none was a HAL ERP provider/data call.

Original E2E inventory's single DEAD_ROUTE_SUSPECTED entry was read independently: **X001**, treasury, **Legacy NewTreasuryTransferPage exported from TreasuryTransferPages.tsx**, route **UNWIRED_COMPONENT**. App.tsx uses the replacement NewTreasuryTransferPage.tsx. This is a legacy unwired component, no confirmed reachable product defect; it does not reduce173/173 local coverage or reopen product development. Original screenshots/evidence were not modified.

Existing containers after read-only inventory: `halerp-rr19-clean-profile-20261004` running on loopback60867; `halerp-e2e-remediation-20261004` running on loopback57794; `halerp-e2e-visual-20261004` stopped. All remain untouched. No approved production host/signing identity/sandbox/account/data run/disposable Windows VM was supplied, so no required host/provider/legal/environment PASS is fabricated.

Blocker accounting by exclusive completion group after the CI correction: **5 owner decisions +6 deployment validations +6 provider/legal pipeline gates +3 authorized data gates +4 disposable environment gates +1 authenticated CI evidence gate +1 final smoke =26**. SEC-01 is the additional monitoring row; RC-01 and closed development findings excluded. **BLOCKERS_CLOSED_WITH_LOCAL_EVIDENCE = 0**. Local actions reduced uncertainty and prepared executable acceptance packets; they do not satisfy missing external evidence.

Next3 actions in priority order:

1. Repository owner retrieves existing exact-HEAD hosted CI run and both job results using CI-01; if successful, it can close without new testing or deployment.
2. Release/operations/security/finance/compliance owners disposition the consolidated decision matrices, name the production host/identities/proxy/custody/signing/backup owners and approve scope/RPO/RTO. Start authoritative provider/legal material requests in parallel through those named owners, without traffic authorization inferred.
3. Authorize/provision the separate normal-policy-compatible disposable Windows VM with PG17 clients and eligible old/current signed artifact identities; execute RR10/RR11 and the two RR19 environment packets there. Deployment/provider/data/signed-release verification then feeds RR20, which remains last.

Final repository review: `git diff --check` passed; `git status --short` and the untracked-file inventory showed only this master evidence document. The complete document was reviewed; all 27 gate IDs, 26 blocking rows, status totals, local evidence links and all 72 business-question references were validated. No tracked production/source/test/configuration/dependency/migration file changed. Ignored local logs/JSON remain separately retained, with no generated binaries/screenshots/temp helpers/secrets added to Git. No commit or push. **PRODUCTION_RELEASE_GATE = NOT_READY.**
