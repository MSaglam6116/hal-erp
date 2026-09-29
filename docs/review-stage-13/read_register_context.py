import csv
import sys
from pathlib import Path
sys.stdout.reconfigure(encoding='utf-8')
root = Path(__file__).resolve().parents[2]
for name in ('final-findings', 'final-risks', 'final-questions'):
    rows = list(csv.DictReader((root / f'docs/review-stage-12/{name}.csv').open(encoding='utf-8-sig')))
    print(name, 'columns:', list(rows[0]))
    for row in rows:
        text = ' '.join(row.values())
        if name == 'final-findings' and row['original_id'] in ('S4-C1', 'S9-C2', 'S9-C4', 'S9-C7', 'S10-C1', 'S10-C5'):
            print(row['original_finding_record'])
        elif any(term in text.lower() for term in ('deadlock', 'lock order', 'organizationstructurepages')):
            print(row)
