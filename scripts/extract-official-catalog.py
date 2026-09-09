"""Offline development tool. Requires PyMuPDF 1.28.2; never called by HAL ERP.

Usage: python scripts/extract-official-catalog.py source.pdf output-directory
Review generated files before adding a NEW Flyway migration. Never overwrite an applied one.
"""
import csv
import hashlib
import importlib.metadata
import json
from pathlib import Path
import sys
import uuid
import pymupdf

EXPECTED_SHA256 = '2d7b56f48f584569b86e91ba98f4d6230ea97ddfcd7ed7b886704d0b7f568afb'
SOURCE_URL = 'https://www.hal.gov.tr/Teblig/Toptanc%C4%B1%20Halinde%20veya%20Hale%20Bildirilerek%20%C4%B0%C5%9Flem%20G%C3%B6recek%20Mallar%20Hakk%C4%B1nda%20Tebli%C4%9F_Ek.pdf'


def stable_id(key):
    return str(uuid.UUID(hashlib.md5(key.encode('utf-8')).hexdigest()))


def quote(value):
    return "'" + value.replace("'", "''") + "'"


def extract(source, output):
    if importlib.metadata.version('pymupdf') != '1.28.2':
        raise ValueError('Use the reviewed PyMuPDF 1.28.2 extractor version')
    checksum = hashlib.sha256(source.read_bytes()).hexdigest()
    if checksum != EXPECTED_SHA256:
        raise ValueError('Unreviewed PDF revision: review source and identity mapping before changing this tool')
    document = pymupdf.open(source)
    assert len(document) == 7
    rows, products, page_counts = [], [], []
    for page_number, page in enumerate(document, 1):
        tables = page.find_tables().tables
        assert len(tables) == 1
        count = 0
        product = None
        for cells in tables[0].extract():
            if cells[2] not in ('Kg', 'Adet', 'Bağ'):
                assert page_number == 1 and cells[0] in (
                    'TOPTANCI HALİNDE VEYA HALE BİLDİRİLEREK İŞLEM GÖRECEK MALLAR LİSTESİ', 'MAL ADI')
                continue
            name, variant, unit = [None if value is None else ' '.join(value.split()) for value in cells]
            if name is not None:
                product_key = f'HKS_TEBLIG:P{len(products)+1:03}'
                product = {'product_key': product_key, 'product_id': stable_id(product_key), 'product_name': name}
                products.append(product)
                variant_number = 0
            assert product and variant and unit
            variant_number += 1
            variant_key = f'{product["product_key"]}:V{variant_number:03}'
            count += 1
            rows.append({**product, 'variant_key': variant_key, 'variant_id': stable_id(variant_key),
                         'variant_name': variant, 'notification_unit': unit, 'source_page': page_number,
                         'source_row': count})
        page_counts.append(count)
    assert page_counts == [38, 41, 39, 43, 41, 47, 32], page_counts
    assert len({row['variant_key'] for row in rows}) == len(rows)
    assert len({p['product_name'] for p in products}) == len(products)
    output.mkdir(parents=True, exist_ok=True)
    with (output / 'official-catalog.csv').open('w', encoding='utf-8', newline='') as file:
        writer = csv.DictWriter(file, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)
    metadata = {'source': 'HKS_TEBLIG', 'url': SOURCE_URL, 'pdf_sha256': checksum,
                'extractor': 'PyMuPDF 1.28.2 find_tables (ruled cells, forward-fill merged MAL ADI only)',
                'products': len(products), 'variants': len(rows), 'rows_per_page': page_counts,
                'notification_units': {u: sum(r['notification_unit'] == u for r in rows) for u in ('Kg', 'Adet', 'Bağ')}}
    (output / 'source.json').write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    sql = ['-- Generated offline by scripts/extract-official-catalog.py; do not edit an applied migration.',
           '-- PDF SHA-256: ' + checksum,
           '-- Source keys identify immutable occurrences in this reviewed appendix, never HKS service IDs.',
           'INSERT INTO official_products(id,source,source_key,name,active) VALUES']
    sql.append(',\n'.join('(' + ','.join(map(quote, [p['product_id'], 'HKS_TEBLIG', p['product_key'], p['product_name']])) + ',TRUE)' for p in products)
               + '\nON CONFLICT (source_key) DO NOTHING;\n')
    sql.append('INSERT INTO official_product_variants(id,product_id,source_key,name,notification_unit,source_page,source_row,active) VALUES')
    sql.append(',\n'.join('(' + ','.join(map(quote, [r['variant_id'], r['product_id'], r['variant_key'], r['variant_name'], r['notification_unit']]))
                          + f",{r['source_page']},{r['source_row']},TRUE)" for r in rows) + '\nON CONFLICT (source_key) DO NOTHING;\n')
    (output / 'seed.sql').write_text('\n'.join(sql), encoding='utf-8')
    print(json.dumps(metadata, ensure_ascii=True))


if __name__ == '__main__':
    extract(Path(sys.argv[1]), Path(sys.argv[2]))
