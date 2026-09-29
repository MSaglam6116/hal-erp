import csv
import hashlib
import json
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "docs/review-stage-13"
S12 = ROOT / "docs/review-stage-12"

HISTORICAL = "4c356e43d14e35093554b36e650d165703e24445"
CURRENT = "032c044b72359463b7daad6b5e73b4bb9416e83e"

def read_csv(path):
    return list(csv.DictReader(path.open(encoding="utf-8-sig", newline="")))

def write_csv(path, fieldnames, rows):
    with path.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=fieldnames, lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)

def link(path, line):
    return f"[`{Path(path).name}:{line}`](../../{path}#L{line})"

findings = read_csv(S12 / "final-findings.csv")
assert len(findings) == 69
assert Counter(row["original_severity"] for row in findings) == Counter({"Low": 35, "Medium": 33, "High": 1})

reconciliation = {
    "S3-C1": {
        "status": "OPEN",
        "evidence": "backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java, cancel, lines 378-392; backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java, cancel/reverse, lines 91-96",
        "reason": "The service rejects only COMPLETED and CANCELLED, the aggregate sets CANCELLED without a DRAFT guard, and the audit still hard-codes fromStatus=DRAFT. REVERSED remains admissible.",
        "implication": "B09 remains applicable: require DRAFT in service/domain and audit the captured prior state.",
    },
    "S4-C1": {
        "status": "OPEN",
        "evidence": "backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java, consignment and transfer constructors, lines 88-102 and 112-118; backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql lines 148-162; backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java, findEligibleAllocationIds, lines 31-49",
        "reason": "The destination lot copies acquisitionType and sourceLot but not producer; V40 requires producer_id NULL for STOCK_TRANSFER; settlement filters the actual destination lot by producer_id and does not traverse ancestry.",
        "implication": "B07 remains applicable and still requires coordinated Java, new-migration, and historical-chain reconciliation.",
    },
    "S9-C2": {
        "status": "OPEN",
        "evidence": "backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java, issue/getSale, lines 64-108; backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java, createPending, lines 31-50; backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceSubmissionRepository.java lines 17-21; backend/src/main/resources/db/migration/V53__einvoice_sale_routing_phase_2.sql lines 18-33; backend/src/main/java/com/halerp/backend/sale/application/SaleService.java, cancel, lines 285-324",
        "reason": "The sale/latest lookup is unlocked, createPending checks invoice number only, the sale index is nonunique, and no sale lifecycle recheck or per-sale reservation serializes issue against a second issue or cancellation.",
        "implication": "B11 remains applicable; the audit fix only removes an earlier blocker and does not add issuance atomicity.",
    },
    "S9-C4": {
        "status": "OPEN",
        "evidence": "backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java, cancelArchiveInvoice, lines 107-117; backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java, cancel, lines 94-103; backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java, recordCancellation, lines 89-98",
        "reason": "Only document type is checked locally before provider.cancelArchiveInvoice. SUCCESS/current-state validation occurs later inside writer.recordCancellation, after the remote mutation.",
        "implication": "B14 remains applicable: reserve/validate an allowed cancellation before the provider call and reconcile the result afterward.",
    },
    "S9-C7": {
        "status": "OPEN",
        "evidence": "backend/src/main/java/com/halerp/backend/einvoice/api/dto/CancelEArchiveInvoiceRequest.java line 7; backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java field/cancel lines 28 and 94-103; backend/src/main/resources/db/migration/V52__einvoice_izibiz_phase_1.sql line 53; backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java, cancelArchiveInvoice, lines 107-117",
        "reason": "The API and audit contract accept 500 safe-text characters, while JPA and V52 store 300. The provider call still precedes the oversized local write.",
        "implication": "B14 remains applicable; align the pre-send request/domain/schema contract. The S10-C1 audit correction does not fix storage width.",
    },
    "S10-C1": {
        "status": "FIXED_IN_CURRENT_SOURCE",
        "evidence": "backend/src/main/java/com/halerp/backend/audit/application/AuditService.java, record/safeMetadata/safeMetadataValue, lines 21-68 and 82-129; backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java, createPending/recordSendAttempt/recordStatus/recordCancellation, lines 31-98",
        "reason": "Create emits invoiceNumber (String, nonblank, safe text, max 16) and documentType (Enum converted to enum-name text, max 10); send-result emits status (Enum, max 20), attemptCount (nonnegative Integer), and optional failureCategory (writer-enforced [A-Z][A-Z0-9_]*, max 60, therefore safe text); refresh emits status plus statusCode (String, safe text, max 10); cancellation emits reason (String, safe text, max 500). Every key is whitelisted. Unknown keys still throw, record still validates authenticated organization ownership, and Propagation.MANDATORY still makes audit part of the caller transaction.",
        "implication": "B01 is complete in current source. This unblocks later e-document paths but does not resolve S9-C1/C2/C4/C7 or provider behavior.",
    },
}

by_id = {row["original_id"]: row for row in findings}
assert set(reconciliation).issubset(by_id)

new_findings = [
    {
        "finding_id": "S13-C1",
        "severity": "Medium",
        "title": "branch activation and operating-mode updates acquire company/branch locks in opposite order",
        "affected_modules": "organization;backend;concurrency",
        "classification": "backend",
        "exact_evidence": "backend/src/main/java/com/halerp/backend/organization/api/BranchController.java, independently reachable PATCH endpoints lines 60-71; backend/src/main/java/com/halerp/backend/organization/application/BranchService.java, updateActive lines 106-124 and updateOperatingMode lines 127-146; backend/src/main/java/com/halerp/backend/organization/application/CompanyService.java, getCompanyForUpdate lines 89-91; backend/src/main/java/com/halerp/backend/organization/persistence/BranchRepository.java, findByIdForUpdate lines 36-38; backend/src/main/java/com/halerp/backend/organization/persistence/CompanyRepository.java, findByIdForUpdate lines 18-20",
        "root_cause": "Both BranchService methods are @Transactional. updateActive obtains the parent company PESSIMISTIC_WRITE lock and then the branch PESSIMISTIC_WRITE lock; updateOperatingMode obtains those same rows in branch-then-company order. The first locks remain transaction-held while the second locks are requested.",
        "scenario": "For branch B under company C, T1 updateActive locks C; T2 updateOperatingMode locks B; T1 waits for B; T2 waits for C. The database must abort a deadlock victim, so one valid admin operation fails.",
        "consequence": "Reachable administrative concurrency failure. Transaction rollback prevents a supported claim of partial data corruption.",
        "smallest_fix": "Use one company-then-branch acquisition order in both paths and revalidate the branch-company relationship after locks are held.",
        "source_changed": "NO",
        "stage12_duplicate_check": "No matching root in final-findings.csv, final-risks.csv, or final-questions.csv; S7-R3 concerns settlement-header ordering, not organization locks.",
    },
    {
        "finding_id": "S13-C2",
        "severity": "Medium",
        "title": "organization detail routes retain and mutate stale company/branch identity",
        "affected_modules": "organization;desktop;operational UI",
        "classification": "frontend",
        "exact_evidence": "desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx, CompanyDetailPage line 24, BranchDetailPage line 30, and BranchOperatingModePanel lines 32-36; desktop/src/renderer/App.tsx route definitions lines 139 and 142",
        "root_cause": "The unkeyed route components do not clear entity/company/dialog state or reject obsolete requests when route IDs change. Company activation uses retained row.id; branch activation uses retained row.id; operating-mode save uses the retained branch prop's id. None proves correspondence to the current route parameter.",
        "scenario": "A is displayed and loading; navigation changes the parameter to B. A completes late (or its confirmation remains open), leaving A displayed under B's URL. Toggle or operating-mode save then mutates A. The backend correctly authorizes A, so the wrong-entity action can succeed.",
        "consequence": "Wrong-company/branch mutation for entities the admin may legitimately access; no cross-tenant bypass is claimed.",
        "smallest_fix": "Clear row/company/dialog state on route change, ignore stale responses with a request generation/abort guard, key/reset the mode panel by branch ID, and require loaded ID equals route ID before mutation.",
        "source_changed": "NO",
        "stage12_duplicate_check": "No organization-detail root appears in the Stage 12 registers. It shares a route-state pattern with other findings but is a separate code site and mutation target.",
    },
]

# Mark the two genuine delta rows as fully inspected without rerunning the comparator.
delta_path = OUT / "delta-files.csv"
delta_rows = read_csv(delta_path)
assert {r["file"] for r in delta_rows} == {
    "backend/src/main/java/com/halerp/backend/audit/application/AuditService.java",
    "backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java",
}
for row in delta_rows:
    row["stage13_full_review"] = "FULL_FILE"
write_csv(delta_path, list(delta_rows[0]), delta_rows)

comparison_path = OUT / "comparison.csv"
comparison_rows = read_csv(comparison_path)
for row in comparison_rows:
    if row["file"] in {r["file"] for r in delta_rows}:
        row["stage13_full_review"] = "FULL_FILE"
write_csv(comparison_path, list(comparison_rows[0]), comparison_rows)

recon_rows = []
for finding_id, current in reconciliation.items():
    old = by_id[finding_id]
    recon_rows.append({
        "historical_key": old["key"],
        "historical_finding_id": finding_id,
        "historical_severity": old["original_severity"],
        "current_status": current["status"],
        "current_source_evidence": current["evidence"],
        "reason": current["reason"],
        "remediation_implication": current["implication"],
        "source_changed": "YES" if any(p in {r["file"] for r in delta_rows} for p in old["reported_file_paths"].split(";")) else "NO",
    })
write_csv(OUT / "finding-reconciliation.csv", list(recon_rows[0]), recon_rows)
write_csv(OUT / "new-findings.csv", list(new_findings[0]), new_findings)

current_rows = []
for old in findings:
    current = reconciliation.get(old["original_id"])
    status = current["status"] if current else "OPEN"
    source_changed = "YES" if any(p in {r["file"] for r in delta_rows} for p in old["reported_file_paths"].split(";")) else "NO"
    evidence = current["evidence"] + ". " + current["reason"] if current else (
        "Carried forward from Stage 12. Its reported evidence paths do not intersect the verified production delta; Stage 13 did not manually re-review this root."
    )
    current_rows.append({
        "key": old["key"],
        "finding_id": old["original_id"],
        "original_severity": old["original_severity"],
        "current_status": status,
        "affected_modules": old["affected_modules"],
        "remediation_batch": old["primary_batch"],
        "source_changed": source_changed,
        "stage13_evidence": evidence,
    })
for new in new_findings:
    current_rows.append({
        "key": "Stage13:" + new["finding_id"],
        "finding_id": new["finding_id"],
        "original_severity": new["severity"],
        "current_status": "OPEN",
        "affected_modules": new["affected_modules"],
        "remediation_batch": "UNASSIGNED",
        "source_changed": new["source_changed"],
        "stage13_evidence": new["exact_evidence"] + ". " + new["root_cause"],
    })
write_csv(OUT / "current-findings.csv", list(current_rows[0]), current_rows)

open_rows = [r for r in current_rows if r["current_status"] != "FIXED_IN_CURRENT_SOURCE"]
open_counts = Counter(r["original_severity"] for r in open_rows)
assert len(open_rows) == 70
assert open_counts == Counter({"Low": 35, "Medium": 34, "High": 1})

risks = read_csv(S12 / "final-risks.csv")
active_risks = [r for r in risks if r["active"].lower() == "true"]
questions = read_csv(S12 / "final-questions.csv")

# Count unique inspected lines from the append-only source-read log.
line_sets = defaultdict(set)
events_path = OUT / "read-events.jsonl"
if events_path.exists():
    for raw in events_path.read_text(encoding="utf-8").splitlines():
        event = json.loads(raw)
        line_sets[(event["kind"], event["file"])].update(range(event["start"], event["end"] + 1))
full_lines = sum(len(lines) for (kind, _), lines in line_sets.items() if kind == "DELTA")
context_lines = sum(len(lines) for (kind, _), lines in line_sets.items() if kind == "CONTEXT")
assert full_lines == 255

metrics = {
    "historical_snapshot": HISTORICAL,
    "current_branch": "develop",
    "current_head": CURRENT,
    "historical_static_coverage": {"reviewed": 1107, "total": 1107},
    "delta_reconciliation": {"present": 1107, "missing": 0, "exact": 1105, "eol_only": 0, "real_content": 2, "new_production_paths": 0, "new_untracked_production_paths": 0},
    "stage13_full_files_reviewed": 2,
    "stage13_full_file_lines": full_lines,
    "bounded_context_lines_read": context_lines,
    "historical_confirmed_findings": {"total": 69, "High": 1, "Medium": 33, "Low": 35},
    "reconciled_historical_findings": {"OPEN": 5, "FIXED_IN_CURRENT_SOURCE": 1, "PARTIALLY_FIXED": 0, "SUPERSEDED": 0, "NEEDS_RUNTIME_VERIFICATION": 0},
    "new_confirmed_findings": {"total": 2, "Critical": 0, "High": 0, "Medium": 2, "Low": 0},
    "new_verification_risks": {"total": 0},
    "current_open_confirmed_findings": {"total": 70, "Critical": 0, "High": 1, "Medium": 34, "Low": 35},
    "current_register_rows": len(current_rows),
    "historical_active_risks_carried_forward_without_full_rereview": len(active_risks),
    "historical_questions_carried_forward_without_full_rereview": len(questions),
    "application_tests_or_builds_run": False,
    "runtime_database_migration_external_actions": False,
    "application_source_modified_during_stage13": False,
}
(OUT / "metrics.json").write_text(json.dumps(metrics, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

(OUT / "README.md").write_text(f"""# Stage 13 — Current develop delta review

Stage 13 reconciles the fully reviewed historical snapshot `{HISTORICAL}` with the current `develop` HEAD `{CURRENT}`. It is a source-only delta review; it does not replace or regenerate Stages 0–12.

## Outcome

The Stage 11 ledger contains 1,107 historical paths. Selecting each path's most recent non-empty recorded source SHA and hashing the current bytes produced **1,105 exact matches, 0 EOL-only mismatches, 2 real-content differences, 0 missing paths, and 0 new production paths**. Both real delta files were read fully (255 current lines):

- `backend/src/main/java/com/halerp/backend/audit/application/AuditService.java`
- `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java`

The supplied 778/309/20 estimate does not describe this workspace. [DELTA_COMPARISON.md](DELTA_COMPARISON.md) records the independently reproduced method and explains why the other 18 proposed paths are exact latest-ledger matches even where Git's canonical LF blob differs from CRLF checkout bytes.

Historical finding **S10-C1 is FIXED_IN_CURRENT_SOURCE**. Five other explicitly requested historical findings remain OPEN: S3-C1, S4-C1, S9-C2, S9-C4, and S9-C7. No finding is partial, superseded, or runtime-only among those six. Two new Medium roots were confirmed from required bounded unchanged context: S13-C1 (opposing branch/company lock order) and S13-C2 (stale organization-detail identity and wrong-entity mutation).

Current arithmetic: **69 historical roots - 1 fixed + 2 new = 70 open confirmed roots**: Critical 0, High 1, Medium 34, Low 35. The machine-readable current register has 71 rows because it retains the fixed historical record for traceability. Unchanged historical roots were carried forward OPEN; they were not represented as manually re-reviewed.

Stage 13 introduced **0 new verification risks and 0 new business/legal/provider questions**. The 53 active Stage 12 risks and 103 Stage 12 questions remain authoritative and were not broadly re-reviewed.

## Bounded findings

- The e-document writer's create, result, refresh, and cancellation metadata now match a fail-closed sink contract. Unknown keys still fail; the tenant ownership check and `MANDATORY` audit transaction remain.
- Trader receipts enforce `TRADER`, and consignment receipts enforce `COMMISSION_AGENT`, on server-side create, update, and completion. `MIXED` admits both. No policy-gate defect was found.
- Transferred consignment provenance still retains `sourceLot` and `CONSIGNMENT` but loses `producer`; UI ancestry does not supply the producer field used by settlement. S4-C1 remains open.
- No receiving weight finding was reopened: the proposed receiving paths are exact ledger matches, and no current delta triggered a new contract review.
- No navigation/role finding was created from unchanged wording or menus.

## Artifacts

- [DELTA_FILES.md](DELTA_FILES.md) and [delta-files.csv](delta-files.csv): the two-file production delta.
- [FINDING_RECONCILIATION.md](FINDING_RECONCILIATION.md) and [finding-reconciliation.csv](finding-reconciliation.csv): the six required historical statuses.
- [NEW_FINDINGS.md](NEW_FINDINGS.md) and [new-findings.csv](new-findings.csv): new source-proven roots.
- [CURRENT_FINDINGS_REGISTER.md](CURRENT_FINDINGS_REGISTER.md) and [current-findings.csv](current-findings.csv): current working set.
- [RISKS_AND_QUESTIONS.md](RISKS_AND_QUESTIONS.md): bounded non-findings and retained validation scope.
- [metrics.json](metrics.json): reconciled counts.

No application source was modified during Stage 13. No Maven/npm test or build, application startup, database connection, migration, or external/provider request occurred.
""", encoding="utf-8")

(OUT / "DELTA_FILES.md").write_text("""# Verified delta files

The current comparison has exactly two real production changes. Both were fully inspected. Context files cited elsewhere retain their historical coverage state and receive no Stage 13 delta credit.

| File | Review group | Current lines | Changed behavior surface |
|---|---|---:|---|
| `backend/src/main/java/com/halerp/backend/audit/application/AuditService.java` | backend/audit/application | 145 | Adds six explicit e-document metadata keys and typed/bounded validation while retaining the whitelist, tenant check, and MANDATORY audit transaction. |
| `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java` | backend/einvoice/application | 110 | Bounds the already-whitelisted `failureCategory` before persistence/audit. Audit shapes for create, send result, refresh, and cancellation were reconciled with the sink. |

The other 18 originally proposed paths are **not deltas**: each matches its latest Stage 11 ledger SHA exactly. Their normalized current content also equals the historical Git blob. They were consulted only where the prompt required a bounded current-source check. See [DELTA_COMPARISON.md](DELTA_COMPARISON.md) and [expected-delta-provenance.json](expected-delta-provenance.json).
""", encoding="utf-8")

recon_md = ["# Historical finding reconciliation", "", "Only the six explicitly required/delta-intersecting historical roots were re-evaluated. All other Stage 12 roots are carried forward OPEN without a claim of manual re-review.", ""]
for row in recon_rows:
    recon_md += [f"## {row['historical_finding_id']} — {row['historical_severity']} — {row['current_status']}", "", f"**Current evidence:** {row['current_source_evidence']}.", "", f"**Reason:** {row['reason']}", "", f"**Remediation implication:** {row['remediation_implication']}", ""]
(OUT / "FINDING_RECONCILIATION.md").write_text("\n".join(recon_md), encoding="utf-8")

new_md = ["# New confirmed findings", "", "Two genuinely new roots were established from bounded current-source checks required by Stage 13. Neither is a production delta; both existed in unchanged context and were absent from the Stage 12 finding/risk/question registers.", ""]
for row in new_findings:
    new_md += [f"## {row['finding_id']} — {row['severity']}: {row['title']}", "", f"- **Exact source:** {row['exact_evidence']}", f"- **Root cause:** {row['root_cause']}", f"- **Concrete scenario:** {row['scenario']}", f"- **Consequence:** {row['consequence']}", f"- **Smallest safe correction:** {row['smallest_fix']}", f"- **Deduplication:** {row['stage12_duplicate_check']}", ""]
(OUT / "NEW_FINDINGS.md").write_text("\n".join(new_md), encoding="utf-8")

(OUT / "RISKS_AND_QUESTIONS.md").write_text(f"""# Risks and questions

## Stage 13 additions

- New verification risks: **0**.
- New business/legal/provider questions: **0**.

The two candidate behaviors were classifiable from source: the organization lock graph and stale route identity are confirmed defects, so they appear as S13-C1/C2 rather than speculative risks.

## Carried-forward scope

The Stage 12 register still contains **{len(active_risks)} active risks** and **{len(questions)} questions**. Their evidence did not intersect the two-file delta, so Stage 13 carries them forward without another full review. Provider/runtime validation remains outstanding where Stage 12 said so; no provider behavior was inferred from the B01 audit change.

## Bounded checks that did not create a root

- Branch policy is server-enforced: `TRADER` at goods-receipt create/update/complete and `COMMISSION_AGENT` at consignment create/update/complete; `MIXED` permits both.
- Transfer provenance remains internally consistent for ancestry display (`sourceLot`) but does not repair producer ownership; that consequence remains S4-C1 rather than a new finding.
- The receiving weight, navigation, role, and wording files proposed in the original estimate are not real deltas. No new root was inferred merely from those unchanged surfaces.
- S10-C1 is a static source fix. Runtime/provider validation was not rerun in this source-only stage, and the fix does not close the pre-existing Stage 9 provider/session/lifecycle findings.
""", encoding="utf-8")

register_md = ["# Current findings register", "", "This register preserves all 69 historical roots and adds two Stage 13 roots. It contains 71 traceability rows: 70 OPEN and one FIXED_IN_CURRENT_SOURCE. Unchanged roots were carried forward, not manually re-reviewed.", "", "| Key | Severity | Current status | Modules | Batch | Source changed | Stage 13 evidence |", "|---|---|---|---|---|---|---|"]
for row in current_rows:
    evidence = row['stage13_evidence'].replace('|', '\\|').replace('\n', ' ')
    register_md.append(f"| {row['key']} | {row['original_severity']} | {row['current_status']} | {row['affected_modules']} | {row['remediation_batch']} | {row['source_changed']} | {evidence} |")
register_md += ["", "## Count reconciliation", "", "- Historical confirmed roots: 69 (High 1, Medium 33, Low 35).", "- Fixed in current source: S10-C1 (Medium).", "- New confirmed roots: S13-C1 and S13-C2 (Medium 2).", "- Current open confirmed roots: **70** (Critical 0, High 1, Medium 34, Low 35).", "", "Per-row Stage 13 evidence is in [current-findings.csv](current-findings.csv)."]
(OUT / "CURRENT_FINDINGS_REGISTER.md").write_text("\n".join(register_md) + "\n", encoding="utf-8")

print(json.dumps({"open_counts": dict(open_counts), "full_lines": full_lines, "context_lines": context_lines, "active_risks": len(active_risks), "questions": len(questions)}, ensure_ascii=False))
