import csv
import hashlib
import json
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "docs/review-stage-13"

required = {
    "README.md", "DELTA_FILES.md", "FINDING_RECONCILIATION.md", "NEW_FINDINGS.md",
    "RISKS_AND_QUESTIONS.md", "CURRENT_FINDINGS_REGISTER.md", "metrics.json",
    "delta-files.csv", "finding-reconciliation.csv", "new-findings.csv", "current-findings.csv",
}
missing_required = sorted(name for name in required if not (OUT / name).is_file())
assert not missing_required, missing_required

prior = json.loads((OUT / "prior-document-hashes.json").read_text(encoding="utf-8"))
changed_prior = []
for relative, expected in prior.items():
    path = ROOT / relative
    actual = hashlib.sha256(path.read_bytes()).hexdigest() if path.is_file() else "MISSING"
    if actual != expected:
        changed_prior.append((relative, expected, actual))
assert not changed_prior, changed_prior

with (OUT / "comparison.csv").open(encoding="utf-8", newline="") as handle:
    comparison = list(csv.DictReader(handle))
assert len(comparison) == 1107
assert len({row["file"] for row in comparison}) == 1107
assert all((ROOT / row["file"]).is_file() for row in comparison)
assert Counter(row["comparison"] for row in comparison) == Counter({"EXACT": 1105, "REAL_CONTENT": 2})
for row in comparison:
    current = hashlib.sha256((ROOT / row["file"]).read_bytes()).hexdigest()
    assert current == row["current_sha256"], (row["file"], current, row["current_sha256"])

delta = [row for row in comparison if row["comparison"] == "REAL_CONTENT"]
assert {row["file"] for row in delta} == {
    "backend/src/main/java/com/halerp/backend/audit/application/AuditService.java",
    "backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java",
}
assert all(row["stage13_full_review"] == "FULL_FILE" for row in delta)

events = [json.loads(line) for line in (OUT / "read-events.jsonl").read_text(encoding="utf-8").splitlines()]
coverage = defaultdict(set)
for event in events:
    coverage[(event["kind"], event["file"])].update(range(event["start"], event["end"] + 1))
for row in delta:
    count = sum(1 for _ in (ROOT / row["file"]).open(encoding="utf-8-sig"))
    assert coverage[("DELTA", row["file"])] == set(range(1, count + 1)), row["file"]

with (OUT / "finding-reconciliation.csv").open(encoding="utf-8", newline="") as handle:
    recon = list(csv.DictReader(handle))
assert {r["historical_finding_id"] for r in recon} == {"S3-C1", "S4-C1", "S9-C2", "S9-C4", "S9-C7", "S10-C1"}
assert Counter(r["current_status"] for r in recon) == Counter({"OPEN": 5, "FIXED_IN_CURRENT_SOURCE": 1})
assert next(r for r in recon if r["historical_finding_id"] == "S10-C1")["current_status"] == "FIXED_IN_CURRENT_SOURCE"

with (OUT / "new-findings.csv").open(encoding="utf-8", newline="") as handle:
    new = list(csv.DictReader(handle))
assert [(r["finding_id"], r["severity"]) for r in new] == [("S13-C1", "Medium"), ("S13-C2", "Medium")]

with (OUT / "current-findings.csv").open(encoding="utf-8", newline="") as handle:
    current = list(csv.DictReader(handle))
assert len(current) == 71
assert len({r["key"] for r in current}) == 71
open_rows = [r for r in current if r["current_status"] != "FIXED_IN_CURRENT_SOURCE"]
assert len(open_rows) == 70
assert Counter(r["original_severity"] for r in open_rows) == Counter({"Low": 35, "Medium": 34, "High": 1})

metrics = json.loads((OUT / "metrics.json").read_text(encoding="utf-8"))
assert metrics["delta_reconciliation"] == {"present": 1107, "missing": 0, "exact": 1105, "eol_only": 0, "real_content": 2, "new_production_paths": 0, "new_untracked_production_paths": 0}
assert metrics["reconciled_historical_findings"] == {"OPEN": 5, "FIXED_IN_CURRENT_SOURCE": 1, "PARTIALLY_FIXED": 0, "SUPERSEDED": 0, "NEEDS_RUNTIME_VERIFICATION": 0}
assert metrics["new_confirmed_findings"]["total"] == len(new) == 2
assert metrics["current_open_confirmed_findings"] == {"total": 70, "Critical": 0, "High": 1, "Medium": 34, "Low": 35}

readme = (OUT / "README.md").read_text(encoding="utf-8")
for phrase in ("1,105 exact matches", "0 EOL-only", "2 real-content", "69 historical roots - 1 fixed + 2 new = 70", "No application source was modified"):
    assert phrase in readme, phrase

status = subprocess.run(["git", "status", "--porcelain"], cwd=ROOT, check=True, capture_output=True, text=True).stdout.splitlines()
assert status and all(line[3:].replace("\\", "/").startswith("docs/review-stage-13/") for line in status), status
head = subprocess.run(["git", "rev-parse", "HEAD"], cwd=ROOT, check=True, capture_output=True, text=True).stdout.strip()
assert head == "032c044b72359463b7daad6b5e73b4bb9416e83e", head

print(json.dumps({
    "required_artifacts": len(required),
    "historical_paths": len(comparison),
    "delta_files_fully_read": len(delta),
    "prior_documents_unchanged": len(prior),
    "reconciled_findings": len(recon),
    "new_findings": len(new),
    "current_open_findings": len(open_rows),
    "working_tree_paths_outside_stage13": 0,
}, ensure_ascii=False))
