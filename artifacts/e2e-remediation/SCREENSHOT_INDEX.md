# Screenshot index

Run ID: `REMEDIATION-20260913-1029`. All files are under `artifacts/e2e-remediation/screenshots/` and were captured from the real Electron renderer.

| # | File | Test case | Expected / actual evidence |
|---:|---|---|---|
| 001 | `001-dashboard-initial.png` | Runtime baseline | Expected TESTHAL01/MRK workspace; actual authenticated dashboard |
| 002 | `002-customer-double-pending.png` | DEF-01 | Expected in-flight protection; actual disabled `Kaydediliyor…` action |
| 003 | `003-customer-single-record.png` | DEF-01 | Expected one customer; actual one `MUS-000003` record |
| 004 | `004-customer-create-audit.png` | DEF-01/02 | Expected one CREATE; actual readable customer audit |
| 005 | `005-dirty-shared-dialog.png` | DEF-04 | Expected shared unsaved dialog; actual standard text/actions |
| 006 | `006-dirty-stay-values.png` | DEF-04A | Expected Stay to preserve data; actual form and values retained |
| 007 | `007-dirty-discard-list.png` | DEF-04B | Expected discard without save; actual customer list and no temporary record |
| 008 | `008-save-clears-dirty.png` | DEF-04C | Expected clean navigation after save; actual list without stale warning |
| 009 | `009-two-customers-one-audit-each.png` | DEF-01/02 | Expected exactly one CREATE per customer; actual `MUS-000003/4` rows |
| 010 | `010-producer-double-pending.png` | DEF-03 | Expected one producer under repeated click; actual completed single navigation state |
| 011 | `011-producer-single-record.png` | DEF-03 | Expected one record/URE; actual `URE-000002` detail |
| 012 | `012-producer-create-audit.png` | DEF-03 | Expected readable CREATE; actual producer name and URE reference |
| 013 | `013-producer-audit-filtered.png` | DEF-03 | Expected no duplicate CREATE; actual filtered single row |
| 014 | `014-receipt-draft-double-pending.png` | DS receipt draft | Expected disabled in-flight action; actual pending draft submission |
| 015 | `015-receipt-single-draft.png` | DS receipt draft | Expected one draft; actual one `MKB-000003` |
| 016 | `016-receipt-finalize-double-pending.png` | DS receipt finalize | Expected non-repeatable finalize; actual disabled pending action |
| 017 | `017-receipt-completed-once.png` | DS receipt finalize | Expected one completion; actual single completed receipt |
| 018 | `018-sale-draft-double-pending.png` | DS sale draft | Expected disabled in-flight action; actual pending draft submission |
| 019 | `019-sale-single-draft.png` | DS sale draft | Expected one draft; actual one `STS-000003` |
| 020 | `020-insufficient-stock-turkish-no-uuid.png` | DEF-05 | Expected readable Turkish error without UUID; actual requested 999 / available 100 KG |
| 021 | `021-sale-finalize-double-pending.png` | DEF-05/DS finalize | Expected valid retry protected in flight; actual disabled finalize action |
| 022 | `022-sale-valid-retry-completed-once.png` | DEF-05/DS finalize | Expected legitimate retry to complete once; actual 30 KG completed sale |
| 023 | `023-isolated-cash-opening.png` | Finance setup | Expected isolated 5,000 TL opening; actual RM-1029-KASA detail |
| 024 | `024-collection-double-pending.png` | DS collection | Expected disabled repeated submit; actual pending action |
| 025 | `025-active-collection-400.png` | DEF-06 | Expected active 400 TL; actual `THS-000003` ledger entry |
| 026 | `026-collection-cancelled-effective-400.png` | DEF-06 | Expected cancelled 10 net zero; actual 350 customer closing balance |
| 027 | `027-producer-payment-double-pending.png` | DS payment | Expected disabled repeated submit; actual `Kaydediliyor…` |
| 028 | `028-producer-payment-active-1000.png` | DEF-06 | Expected active 1,000 TL; actual `ODM-000003` |
| 029 | `029-producer-payment-cancelled-effective-1000.png` | DEF-06 transition | Cancellation accepted while refresh pending; settled proof is 030 |
| 030 | `030-producer-payment-ledger-effective-1000.png` | DEF-06 | Expected cancelled 10 net zero; actual 250 producer closing balance and four ledger movements |
| 031 | `031-dashboard-effective-totals.png` | DEF-06 | Expected 400 / 1,000; actual dashboard exact totals |
| 032 | `032-collection-report-effective-400.png` | DEF-06 | Expected canonical effective 400; actual filtered report total 400 with active/cancelled rows |
| 033 | `033-producer-payment-report-effective-1000.png` | DEF-06 | Expected canonical effective 1,000; actual filtered report total 1,000 with active/cancelled rows |
| 034 | `034-treasury-transfer-double-pending.png` | DS treasury transfer | Expected non-repeatable confirm; actual disabled `İşleniyor…` |
| 035 | `035-treasury-transfer-single-record.png` | DS treasury transfer | Expected one business record; actual `KTR-000002` |
| 036 | `036-treasury-transfer-reversed.png` | Treasury reconciliation | Expected append-only reversal; actual reversed transfer detail |
| 037 | `037-treasury-balanced-after-reversal.png` | Treasury reconciliation | Expected 4,400 cash / 0 bank; actual exact balances |
| 038 | `038-subscription-order-double-pending.png` | DS subscription negative setup | Existing pending order caused expected domain rejection; clean proof is 039–040 |
| 039 | `039-subscription-order-double-pending-clean.png` | DS subscription order | Expected same-tick lock; actual disabled `Talep oluşturuluyor…` after two clicks |
| 040 | `040-subscription-order-single-record.png` | DS subscription order | Expected one request/reference; actual one `HAL-SIP-000085` |
| 041 | `041-reminder-created-readable-title.png` | DEF-07 setup | Expected distinctive title; actual reminder detail |
| 042 | `042-note-created-readable-title.png` | DEF-07 setup | Expected distinctive note title; actual customer note card |
| 043 | `043-audit-readable-note-reminder-labels.png` | DEF-07 | Expected labels primary; actual note create/update and reminder create titles above technical identity |
| 044 | `044-audit-note-filter-readable-label.png` | DEF-07 note | Expected readable note labels; actual filtered audit rows |
| 045 | `045-audit-reminder-filter-readable-label.png` | DEF-07 reminder | Expected readable reminder title; actual filtered audit row |
| 046 | `046-inventory-reconciled-expected-stock.png` | Inventory reconciliation | Expected 70 KG PEMBE; actual stock list 70 KG |
| 047 | `047-inventory-fifo-one-receipt-one-sale.png` | Inventory reconciliation | Expected one +100 and one −30; actual two movements on one FIFO lot |
| 048 | `048-stock-adjustment-double-pending.png` | DS adjustment setup | Expected confirmation before posting; actual confirmation dialog |
| 049 | `049-stock-adjustment-confirm-double-pending.png` | DS stock adjustment | Expected non-repeatable confirm; actual disabled `İşleniyor…` |
| 050 | `050-stock-adjustment-single-record.png` | DS stock adjustment | Expected one record; actual one `SDZ-000002` and one 5 KG lot |
| 051 | `051-stock-adjustment-reversed-no-drift.png` | Inventory reconciliation | Expected reversal; actual append-only reversed state |
| 052 | `052-inventory-final-no-drift.png` | Inventory reconciliation | Expected return to 70 KG; actual final stock 70 KG |
| 053 | `053-stock-transfer-blocked-single-branch.png` | DS stock transfer | Distinct target required; actual form exposes only MRK, so GUI case is BLOCKED |

Screenshot count: **53**.
