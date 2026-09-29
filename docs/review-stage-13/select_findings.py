import csv
import sys
from pathlib import Path

sys.stdout.reconfigure(encoding='utf-8')

root = Path(__file__).resolve().parents[2]
rows = list(csv.DictReader((root / 'docs/review-stage-12/final-findings.csv').open(encoding='utf-8-sig')))
for row in rows:
    print(row['key'], row['original_severity'], row['title'])
delta = {r['file'] for r in csv.DictReader((root / 'docs/review-stage-13/delta-files.csv').open(encoding='utf-8-sig'))}
for row in rows:
    if any(p in delta for p in row['reported_file_paths'].split(';')) or row['original_id'] in ('S3-C1', 'S4-C1'):
        print({k: row[k] for k in ('key', 'original_id', 'stage', 'original_severity', 'title', 'root_cause', 'primary_batch')})
        print(row['original_finding_record'])
