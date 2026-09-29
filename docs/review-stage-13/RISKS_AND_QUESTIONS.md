# Risks and questions

## Stage 13 additions

- New verification risks: **0**.
- New business/legal/provider questions: **0**.

The two candidate behaviors were classifiable from source: the organization lock graph and stale route identity are confirmed defects, so they appear as S13-C1/C2 rather than speculative risks.

## Carried-forward scope

The Stage 12 register still contains **53 active risks** and **103 questions**. Their evidence did not intersect the two-file delta, so Stage 13 carries them forward without another full review. Provider/runtime validation remains outstanding where Stage 12 said so; no provider behavior was inferred from the B01 audit change.

## Bounded checks that did not create a root

- Branch policy is server-enforced: `TRADER` at goods-receipt create/update/complete and `COMMISSION_AGENT` at consignment create/update/complete; `MIXED` permits both.
- Transfer provenance remains internally consistent for ancestry display (`sourceLot`) but does not repair producer ownership; that consequence remains S4-C1 rather than a new finding.
- The receiving weight, navigation, role, and wording files proposed in the original estimate are not real deltas. No new root was inferred merely from those unchanged surfaces.
- S10-C1 is a static source fix. Runtime/provider validation was not rerun in this source-only stage, and the fix does not close the pre-existing Stage 9 provider/session/lifecycle findings.
