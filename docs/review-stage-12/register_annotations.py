"""Retain original question records; classifications are Stage 12 editorial tags."""
# One PRIMARY category per original compound record; additional_topics do not
# change accounting. B business/product, L legal/regulatory, E provider/external,
# R runtime/deployment. Original questions were not assigned a severity.
QUESTION_CATEGORIES = {
1:'B B B B R R R',
2:'B B B B B B R B R B',
3:'B B B B B B B E B',
4:'B B B B B B B B B B',
5:'L E B B B B B B B B',
6:'B B B B B B B',
7:'B B B B B B B L',
8:'E B E E E R E E L B B B B E B',
9:'B L E B E E L B E',
10:'B B B B B B B B B B B',
11:'R R R R R R R',
}
TOPICS = {
'S1-Q2':'logout/revocation', 'S1-Q3':'historic activity/access', 'S1-Q5':'deployment security/clock', 'S1-Q6':'deployment security/clock', 'S1-Q7':'schema ownership/audit',
'S2-Q1':'commercial preview contract','S2-Q6':'commercial applicability','S2-Q7':'deployment security/clock','S2-Q9':'input/resource bounds','S2-Q10':'decimal/preview contract',
'S3-Q2':'historic activity/access','S3-Q5':'commercial applicability','S3-Q6':'draft revision policy','S3-Q7':'historical labels','S3-Q8':'official/local cancellation','S3-Q9':'internal validation contract',
'S4-Q1':'branch read scope','S4-Q3':'consignment destination mode','S4-Q4':'FIFO age','S4-Q5':'business-date semantics','S4-Q6':'historic activity/access','S4-Q7':'untouched reversal policy','S4-Q8':'draft revision policy',
'S5-Q1':'official/local cancellation','S5-Q2':'official/local cancellation','S5-Q3':'stale-claim operator approval','S5-Q4':'allocation cent rounding','S5-Q5':'producer charge allocation','S5-Q6':'draft revision policy','S5-Q7':'decimal/wire contract','S5-Q8':'historical labels','S5-Q10':'DRAFT HKS reservation identity',
'S6-Q1':'opening/branch attribution','S6-Q2':'cash branch attribution','S6-Q3':'historic activity/access','S6-Q5':'decimal/wire contract','S6-Q6':'submission/replay policy','S6-Q7':'dirty dialog policy',
'S7-Q1':'allocation cent rounding','S7-Q2':'producer charge allocation','S7-Q4':'historic activity/access','S7-Q6':'business-date semantics','S7-Q7':'settlement input/approval contract','S7-Q8':'statutory deductions',
'S8-Q1':'official source lifecycle','S8-Q2':'DRAFT HKS reservation identity','S8-Q3':'official/local cancellation','S8-Q4':'provider idempotency/uncertainty','S8-Q5':'official supersession','S8-Q6':'provider environment selection','S8-Q7':'official location evidence','S8-Q8':'official unit mapping','S8-Q9':'statutory deductions','S8-Q10':'allocation cent rounding','S8-Q11':'assessment supersession','S8-Q12':'historic activity/access','S8-Q14':'official supersession',
'S9-Q1':'external UBL binding','S9-Q2':'legal numbering/gaps','S9-Q3':'registry/alias contract','S9-Q4':'sender/environment selection','S9-Q5':'provider identity/status','S9-Q6':'provider idempotency/uncertainty','S9-Q7':'official/local cancellation','S9-Q8':'evidence retention','S9-Q9':'provider idempotency/uncertainty',
'S10-Q1':'opening adoption semantics','S10-Q2':'opening precision/rounding','S10-Q3':'opening/branch attribution','S10-Q4':'submission/replay policy','S10-Q5':'opening recovery surface','S10-Q6':'untouched reversal policy','S10-Q10':'sensitive free text policy',
'S11-Q1':'deployment bootstrap','S11-Q2':'deployment DB privileges','S11-Q3':'deployment security/clock','S11-Q4':'provider environment selection','S11-Q5':'recovery objectives','S11-Q6':'packaging policy','S11-Q7':'native trust/dirty policy',
}
QUESTION_STATUS = {
'S1-Q7':('PARTIALLY_RESOLVED','Stage 11 O establishes independent assignment FKs and existing writers; no new public foreign-assignment path. Audit SQL cannot replace missing event calls. Existing test-suite clause remains unassessed.'),
'S2-Q8':('PARTIALLY_RESOLVED','Stage 6 treasury trace resolves supplied code: V51 accepts custom immutable code, otherwise server KSA numbering. Product default-page policy remains open.'),
'S5-Q4':('OPEN','Stage 7 E confirms the split example can total .02 versus .01. Current portion-rounded source contract is known; desired apportionment remains a business decision.'),
'S5-Q10':('OPEN','Stage 8 G/S follows retained reservation FK and draft item replacement; BUSINESS-RULE DEPENDENT, not a confirmed freeze defect.'),
}
RISK_STATUS = {
'Stage5:S5-R4':('SUPERSEDED_SPLIT','Stage9:S9-C2;Stage9:S9-R2;S5-Q1;S9-Q7','Per-sale reservation/issue race is now confirmed S9-C2. Distributed uncertainty is retained in S9-R2. Operational/legal cancellation policy remains questions. Retain original history; exclude only this superseded record from remaining-risk count.'),
'Stage5:S5-R5':('OPEN_PARTIALLY_SUPERSEDED','Stage8:S8-R1;Stage5:S5-C4','HKS committed-marker/network portion is followed in S8-R1. Claim insertion/cancellation and other cross-module concurrency obligations remain; do not treat the entire risk as closed.'),
'Stage1:R1':('OPEN','Stage3:S3-R1;Stage4:S4-R1;Stage5:S5-R1;Stage6:S6-R1;Stage8:S8-R4;Stage10:S10-R1','Later actual callers retain controller guards and tenant checks. No new reachable IDOR established. Different application-service sites are a boundary pattern, not one automatic global permission patch.'),
'Stage1:R2':('OPEN','S3-Q2;S4-Q6;S6-Q3','New normal operations generally validate active branch/company; historical reads/reversals differ deliberately. Sentinel consumers scoped safely where followed; remaining policy is explicit, not a cross-tenant defect.'),
'Stage1:R5':('OPEN','S1-Q7','Stage 11 O establishes surviving independent assignment FKs. Reviewed writers validate ownership. Defense-in-depth risk remains without a demonstrated foreign assignment HTTP path.'),
'Stage1:R6':('OPEN','Stage9:S9-R4;Stage11:S11-R3','Foundation responses remain sanitized. Provider diagnostic bounds and support redaction have concrete narrower risks; no actual secret leak established.'),
'Stage10:S10-R6':('OPEN','S11-Q3','Stage 11 UTC Clock does not establish JVM LocalDate/DB/workstation agreement. Deployment-specific midnight verification remains.'),
}
