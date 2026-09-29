# Independently recomputed input delta

Historical authority: Stage11 coverage checklist, 1,107 unique paths, recorded snapshot `4c356e43d14e35093554b36e650d165703e24445`.

Current repository: clean `develop` at **032c044b72359463b7daad6b5e73b4bb9416e83e** before this documentation directory was created. Read-only Git history is `4c356e4 → 0937b32` (review documentation) `→ 032c044` (e-document audit contract). No reset/restore/discard occurred.

## Method and result

For each Stage11 row, choose the most recent non-empty SHA column: stage11 down through stage2, then the original `sha256`. Compare current raw SHA256 first. If different, compare SHA256 of current bytes normalized from CRLF to LF, and of that canonical content rendered uniformly CRLF. Only a remaining mismatch needs a bounded historical Git blob comparison; those blobs' LF/CRLF hashes must also account for the recorded SHA. No other whitespace, encoding, BOM or final-newline normalization is performed. Hashing does not grant implementation coverage.

| Category | Supplied approximate expectation | Actual latest-ledger comparison |
| --- | ---: | ---: |
| Historical paths present |1,107|**1,107**|
| Missing |0|**0**|
| Exact raw hash match |778|**1,105**|
| Line-ending-only mismatch |309|**0**|
| Real content difference |20|**2**|
| New production paths |not established|**0**|
| Untracked new production paths |not established|**0**|

The only real differences are AuditService.java and EInvoiceSubmissionWriter.java. Historical Git blob provenance validates both latest recorded SHAs as a raw/LF/CRLF variant. The other18 expected paths match their latest ledger hashes **exactly** and separately match historical Git **after CRLF/LF normalization**. Their current CRLF bytes differ from Git's canonical LF blobs, which is not a ledger hash mismatch or source change. Thus comparing against Git blob hashes alone would answer a different question from the requested latest recorded source SHA comparison.

This is not an unexplained adjustment to force the expected totals: [comparison.csv](comparison.csv) contains all1,107 per-path classifications, selected SHA columns and current/recorded hashes; [expected-delta-provenance.json](expected-delta-provenance.json) independently checks all20 supplied paths against Git historical bytes. [comparison-summary.json](comparison-summary.json) lists the18 expected-but-not-real paths. No evidence in this workspace establishes the proposed18 other implementation changes or the proposed309 ledger EOL mismatches; the supplied estimates describe a different comparison/workspace state. Their original derivation is not available, so no cause outside the measured repository is invented.

New-file discovery enumerates only normal production roots: backend/src/main/java, backend/src/main/resources, desktop/src/main, desktop/src/preload and desktop/src/renderer. Test paths, review docs and generated build output are excluded. No new file was found. Other historical tooling/build targets remain covered by the1,107-path comparison.

This discrepancy was documented before implementation inspection. Stage13 uses the verified **two-file** production delta, not the supplied20-path assumption. Requested old-finding/branch/UI/mode/provenance checks may consult bounded unchanged context, without assigning delta credit or claiming those files changed.
