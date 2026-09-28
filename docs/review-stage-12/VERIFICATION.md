# Finding and coverage accounting

This is verification of **review documentation**, not application behavior, tests or builds. No new coverage is awarded. The exact Stage11 original-path reconciliation remains authoritative.

## Parsed records

| Original stage | Confirmed headings | Risk records | Question items | Regression recommendation rows |
| --- | --- | --- | --- | --- |
|1|5|6|7|14|
|2|7|5|10|14|
|3|5|3|9|14|
|4|6|4|10|14|
|5|5|5|10|14|
|6|8|5|7|12|
|7|6|4|8|14|
|8|8|5|15|16|
|9|7|6|9|13|
|10|10|6|11|13|
|11|2|5|7|11|
|**Total original records**|**69**|**54**|**103**|**149**|

Confirmed severities are Critical0 / High1 / Medium33 / Low35, unchanged from the original headings. Confirmed IDs are unique within stage, not globally in the first two stages. All69 source headings, original full finding blocks and their severities appear once in the final CSV and final finding Markdown.

## Explicit reconciliation differences

1. **Original ID preservation:** Stage1 and Stage2 use `C1` etc. `Stage1:C1` / `Stage2:C1` are additional keys, never silent replacements by invented `S1-C1`/`S2-C1` IDs. Batch shorthand `1:C1`/`2:C1` is explained by its stage.
2. **Unrated risks:** Stage1's six risks have no severity in their original table. The final ledger keeps `UNSPECIFIED`. They are not silently inserted into Low or Medium totals.
3. **S5-R4 promotion/split:** S9-C2 establishes per-sale reservation/lifecycle interleaving; S9-R2 retains distributed uncertainty; S5-Q1/S9-Q7 retain legal/local cancellation policy. Only the superseded parent is excluded from remaining risks. Result:53 = Medium15 + Low32 + unspecified6, with Critical0/High0. S5-R5 has only a partially superseded HKS portion and remains open for other cancellation/claim races.
4. **Question identity/count unit:** Original questions were numbered/bulleted, without stable Q IDs. Stage12 adds traceability keys and preserves wording/source item. Stage11 expresses seven questions as clauses in one unresolved paragraph; each is retained. Stage1's last no-runtime-verification statement is a limitation, not a policy question. Compound/repeated questions are linked by topic, not silently deleted. Source fact resolution does not automatically approve business policy.
5. **Partial resolutions:** S1-Q7 assignment schema inquiry and S2-Q8 treasury supplied-code portion have later source answers; each compound record retains its unresolved remainder. No whole record is falsely marked closed.
6. **Test provenance:**149 compound table rows are retained. Header rows, including Stage9 `Scope`, are not tests. Repeated assertions become shared master-plan families with distinct datasets/sites. No claim of149 independent new tests is made.
7. **No severity changes/new defects:** Follow-up transfer, settlement, HKS, reporting, invoice UI and surviving schema evidence remain attached to primary roots. Independent UI sites with the same failure pattern and the independent audit/report roots remain separate. S9-C1 remains High. No confirmed defect is closed by default-off configuration or another failing operation.

## Documentation assertions

- Stage1–11 README confirmed headings parsed and compared with extracted records, CSV and final Markdown:69, no missing/duplicate record.
- Original risk/question key sets and verbatim evidence compared with final registers:54/103, no missing/duplicate; superseded risks require links/reason.
-69 confirmed roots assigned once to47 batches; prerequisite graph is acyclic and respects seven waves.
- All34 High/Medium roots have an explicit primary regression scenario; all69 have one.149 source recommendation rows retain their original text and source line.
- Original Stage0 and authoritative Stage11 coverage CSV path sets are identical:1107 unique entries, no duplicate/missing path,0 NOT_REVIEWED. Stage12 copies no coverage fields, awards no full-file/context credit and reads no application source.
-138 prior-stage document files hash-checked unchanged. Stage0–11 records, findings and coverage fields are not rewritten.
- Required outputs exist; local report/application path links checked by filesystem metadata only; local Stage12 anchors checked. This is not application source consultation or runtime validation.
- Ledger-derived metrics reconcile mandatory3 / conditional5 schema roots and28 historical candidates (7 definite-if-affected /21 potential /41 no-repair).

`verify_documents.py` checks document/CSV consistency. `generate_ledgers.py` and `finish_appendices.py` only format reviewed-document data; `read_reports.py`, `extract_registers.py` and `inspect_records.py` are documentation readers. They import no application modules, execute no maintenance/application scripts and open no database/provider connection. Formatting/check helper assertions caught a generator issue and an expected not-yet-created link during authoring; these were corrected before final verification, not application defect reports.

Final Git read-only status/revision/diff checks retain the specified develop snapshot and show no tracked application changes. The output is confined to `docs/review-stage-12/`. No fix, test/runtime/provider/data action is certified by these checks.
