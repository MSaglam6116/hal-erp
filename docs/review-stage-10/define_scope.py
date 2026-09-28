"""Record scope decisions against the exact previous cumulative ledger, not a folder scan."""
from pathlib import Path
from collections import Counter
import csv,json
OUT=Path(__file__).resolve().parent
with (OUT/'starting-not-reviewed.csv').open(encoding='utf-8',newline='') as f:rows=list(csv.DictReader(f))
business_batches={'B017','B018','B019','B020','B021',*[f'B{i}' for i in range(107,126)],
                  *[f'B{i}' for i in range(128,136)],*[f'B{i}' for i in range(141,146)],
                  *[f'B{i}' for i in range(162,169)],*[f'B{i}' for i in range(171,175)],
                  'B205','B206','B207','B221','B222'}
migrations={'V13__audit_events.sql','V24__operational_notes_and_reminders.sql','V25__pilot_onboarding_and_import.sql',
            'V27__platform_administration_and_subscriptions.sql','V28__platform_product_catalog_and_subscription_history.sql',
            'V29__protect_catalog_first_sale_and_commercial_snapshots.sql',
            'V34__subscription_duration_units.sql','V35__subscription_bank_transfer_orders.sql','V38__harden_subscription_orders.sql'}
for row in rows:
    selected=row['batch'] in business_batches or row['file'].split('/')[-1] in migrations
    row['stage_10_scope']='REVIEW_FULL_STAGE_10' if selected else 'DEFER_STAGE_11'
    if selected:row['scope_reason']='ledger-assigned remaining business/UI workflow, including its owned applied schema'
    elif row['batch']=='B126':row['scope_reason']='Actuator application-info contributor; framework diagnostics plumbing'
    elif row['review_group']=='migration':row['scope_reason']='general/auth/organization or mixed already-reviewed master/commercial schema; Stage 11 full coverage, relevant excerpts only if needed'
    else:row['scope_reason']='primarily bootstrap, runtime, build, generic style/asset/configuration or tooling'
with (OUT/'scope-decisions.csv').open('w',encoding='utf-8',newline='') as f:
    w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows)
for scope in ['REVIEW_FULL_STAGE_10','DEFER_STAGE_11']:
    selected=[r for r in rows if r['stage_10_scope']==scope]
    print(scope,len(selected))
    for group,count in sorted(Counter(r['review_group'] for r in selected).items()):print(count,group)
    if scope=='DEFER_STAGE_11':
        doc=['# Exact files intentionally deferred to Stage 11','',
             'These 32 entries come from the 196-file Stage 9 remainder. They receive no Stage 10 full-file credit. No file is consumed merely to approach 100%. V29 is fully business-owned subscription/catalog integrity and is covered in Stage 10.','',
             '| Actual review_group | Files |','| --- | ---: |']
        for group,count in sorted(Counter(r['review_group'] for r in selected).items()):doc.append(f'| {group} | {count} |')
        doc.extend(['','## Exact file checklist',''])
        for r in selected:doc.append(f'- [ ] `{r["file"]}` — {r["batch"]}; {r["scope_reason"]}.')
        (OUT/'DEFERRED_STAGE_11.md').write_text('\n'.join(doc)+'\n',encoding='utf-8')
assert len(rows)==196 and sum(r['stage_10_scope']=='REVIEW_FULL_STAGE_10' for r in rows)==164
