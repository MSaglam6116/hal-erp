# Proposed review sequence

Start only after Stage 1 approval. Every coverage-checklist file is assigned exactly once in `review-batches.csv`. These are source-review work packets, not claims of review. Each packet contains at most 12 files and targets at most 1,800 lines; an oversized single file must be split at type/method boundaries during review and remains pending until all portions are reviewed. Related migrations and desktop counterparts should be consulted as context without marking them reviewed early.

Sequence: shared tenant/security boundaries; authentication/organization/users; platform/subscriptions; numbering and master data; commercial rules; receiving/consignment; inventory; sales; financial/treasury/settlements; HKS in sublayers; e-invoice; operational/reporting/audit/onboarding/support; desktop groups; migrations/resources and delivery tooling. A workflow integration pass follows the relevant source batches.

For each batch, record files actually inspected, evidence and unresolved questions. Keep discovery, structural mapping, detailed review and runtime validation separate. Do not run tests or services without a later explicit change of scope. End each packet with a resumable note; avoid re-reading unrelated modules.

| Batch | Review group | Files | Source lines | Size note |
| --- | --- | --- | --- | --- |
| B001 | backend/shared/api | 4 | 547 |  |
| B002 | backend/shared/application | 2 | 74 |  |
| B003 | backend/shared/configuration | 3 | 138 |  |
| B004 | backend/shared/domain | 1 | 10 |  |
| B005 | backend/shared/security | 9 | 530 |  |
| B006 | backend/shared/support | 7 | 362 |  |
| B007 | backend/auth/api | 6 | 74 |  |
| B008 | backend/auth/application | 4 | 295 |  |
| B009 | backend/organization/api | 11 | 309 |  |
| B010 | backend/organization/application | 10 | 429 |  |
| B011 | backend/organization/domain | 5 | 314 |  |
| B012 | backend/organization/persistence | 3 | 87 |  |
| B013 | backend/user/api | 7 | 111 |  |
| B014 | backend/user/application | 7 | 354 |  |
| B015 | backend/user/domain | 3 | 131 |  |
| B016 | backend/user/persistence | 2 | 50 |  |
| B017 | backend/platform/api | 12 | 342 |  |
| B018 | backend/platform/api | 6 | 129 |  |
| B019 | backend/platform/application | 9 | 627 |  |
| B020 | backend/platform/domain | 5 | 305 |  |
| B021 | backend/platform/persistence | 4 | 60 |  |
| B022 | backend/subscription/api | 12 | 220 |  |
| B023 | backend/subscription/application | 8 | 789 |  |
| B024 | backend/subscription/domain | 8 | 459 |  |
| B025 | backend/subscription/persistence | 3 | 102 |  |
| B026 | backend/businessnumber/api | 1 | 15 |  |
| B027 | backend/businessnumber/persistence | 1 | 33 |  |
| B028 | backend/producer/api | 4 | 114 |  |
| B029 | backend/producer/application | 2 | 125 |  |
| B030 | backend/producer/domain | 2 | 117 |  |
| B031 | backend/producer/persistence | 1 | 43 |  |
| B032 | backend/customer/api | 6 | 120 |  |
| B033 | backend/customer/application | 5 | 142 |  |
| B034 | backend/customer/domain | 4 | 122 |  |
| B035 | backend/customer/persistence | 2 | 48 |  |
| B036 | backend/product/api | 12 | 174 |  |
| B037 | backend/product/application | 12 | 405 |  |
| B038 | backend/product/application | 2 | 18 |  |
| B039 | backend/product/domain | 5 | 181 |  |
| B040 | backend/product/persistence | 3 | 69 |  |
| B041 | backend/commercial/api | 12 | 230 |  |
| B042 | backend/commercial/api | 1 | 12 |  |
| B043 | backend/commercial/application | 12 | 490 |  |
| B044 | backend/commercial/domain | 10 | 326 |  |
| B045 | backend/commercial/persistence | 5 | 121 |  |
| B046 | backend/receiving/api | 6 | 163 |  |
| B047 | backend/receiving/application | 12 | 627 |  |
| B048 | backend/receiving/application | 1 | 5 |  |
| B049 | backend/receiving/domain | 3 | 181 |  |
| B050 | backend/receiving/persistence | 2 | 53 |  |
| B051 | backend/consignment/api | 6 | 151 |  |
| B052 | backend/consignment/application | 4 | 382 |  |
| B053 | backend/consignment/domain | 3 | 188 |  |
| B054 | backend/consignment/persistence | 2 | 42 |  |
| B055 | backend/inventory/api | 12 | 299 |  |
| B056 | backend/inventory/api | 5 | 14 |  |
| B057 | backend/inventory/application | 12 | 713 |  |
| B058 | backend/inventory/domain | 12 | 424 |  |
| B059 | backend/inventory/domain | 2 | 5 |  |
| B060 | backend/inventory/persistence | 12 | 398 |  |
| B061 | backend/inventory/persistence | 2 | 18 |  |
| B062 | backend/sale/api | 8 | 167 |  |
| B063 | backend/sale/application | 12 | 678 |  |
| B064 | backend/sale/application | 1 | 5 |  |
| B065 | backend/sale/domain | 4 | 183 |  |
| B066 | backend/sale/persistence | 4 | 82 |  |
| B067 | backend/financial/api | 9 | 212 |  |
| B068 | backend/financial/application | 12 | 518 |  |
| B069 | backend/financial/domain | 8 | 259 |  |
| B070 | backend/financial/persistence | 7 | 205 |  |
| B071 | backend/treasury/api | 11 | 37 |  |
| B072 | backend/treasury/application | 8 | 119 |  |
| B073 | backend/treasury/domain | 7 | 60 |  |
| B074 | backend/treasury/persistence | 4 | 32 |  |
| B075 | backend/settlement/api | 9 | 221 |  |
| B076 | backend/settlement/application | 4 | 385 |  |
| B077 | backend/settlement/domain | 5 | 362 |  |
| B078 | backend/settlement/persistence | 3 | 94 |  |
| B079 | backend/hks/api | 12 | 538 |  |
| B080 | backend/hks/api | 12 | 147 |  |
| B081 | backend/hks/api | 12 | 158 |  |
| B082 | backend/hks/api | 12 | 175 |  |
| B083 | backend/hks/api | 11 | 100 |  |
| B084 | backend/hks/application | 12 | 1569 |  |
| B085 | backend/hks/application | 12 | 1406 |  |
| B086 | backend/hks/application | 9 | 888 |  |
| B087 | backend/hks/configuration | 3 | 115 |  |
| B088 | backend/hks/domain | 12 | 814 |  |
| B089 | backend/hks/domain | 12 | 759 |  |
| B090 | backend/hks/domain | 12 | 775 |  |
| B091 | backend/hks/domain | 11 | 498 |  |
| B092 | backend/hks/integration | 12 | 383 |  |
| B093 | backend/hks/integration | 12 | 535 |  |
| B094 | backend/hks/integration | 12 | 680 |  |
| B095 | backend/hks/integration | 5 | 262 |  |
| B096 | backend/hks/persistence | 12 | 375 |  |
| B097 | backend/hks/persistence | 8 | 157 |  |
| B098 | backend/einvoice/api | 12 | 230 |  |
| B099 | backend/einvoice/api | 3 | 28 |  |
| B100 | backend/einvoice/application | 11 | 683 |  |
| B101 | backend/einvoice/configuration | 1 | 54 |  |
| B102 | backend/einvoice/domain | 7 | 359 |  |
| B103 | backend/einvoice/integration | 12 | 320 |  |
| B104 | backend/einvoice/integration | 12 | 537 |  |
| B105 | backend/einvoice/integration | 3 | 100 |  |
| B106 | backend/einvoice/persistence | 4 | 93 |  |
| B107 | backend/operational/api | 12 | 68 |  |
| B108 | backend/operational/application | 8 | 115 |  |
| B109 | backend/operational/domain | 7 | 95 |  |
| B110 | backend/operational/persistence | 4 | 66 |  |
| B111 | backend/dashboard/api | 3 | 73 |  |
| B112 | backend/dashboard/application | 1 | 140 |  |
| B113 | backend/dashboard/persistence | 1 | 67 |  |
| B114 | backend/report/api | 4 | 201 |  |
| B115 | backend/report/application | 6 | 299 |  |
| B116 | backend/report/persistence | 1 | 5 |  |
| B117 | backend/audit/api | 2 | 47 |  |
| B118 | backend/audit/application | 3 | 187 |  |
| B119 | backend/audit/domain | 3 | 90 |  |
| B120 | backend/audit/persistence | 1 | 62 |  |
| B121 | backend/onboarding/api | 8 | 107 |  |
| B122 | backend/onboarding/application | 11 | 739 |  |
| B123 | backend/onboarding/domain | 8 | 232 |  |
| B124 | backend/onboarding/persistence | 3 | 58 |  |
| B125 | backend/support/api | 1 | 20 |  |
| B126 | backend/support/application | 1 | 22 |  |
| B127 | backend/(bootstrap)/configuration | 1 | 13 |  |
| B128 | desktop/audit/API client | 1 | 12 |  |
| B129 | desktop/audit/page | 1 | 251 |  |
| B130 | desktop/audit/shared utility / configuration | 1 | 26 |  |
| B131 | desktop/audit/types | 1 | 43 |  |
| B132 | desktop/calendar/component / context | 2 | 115 |  |
| B133 | desktop/calendar/hook | 1 | 41 |  |
| B134 | desktop/calendar/page | 1 | 79 |  |
| B135 | desktop/calendar/shared utility / configuration | 1 | 66 |  |
| B136 | desktop/currentAccounts/API client | 1 | 31 |  |
| B137 | desktop/currentAccounts/component / context | 3 | 112 |  |
| B138 | desktop/currentAccounts/page | 7 | 258 |  |
| B139 | desktop/currentAccounts/shared utility / configuration | 2 | 40 |  |
| B140 | desktop/currentAccounts/types | 1 | 54 |  |
| B141 | desktop/dashboard/API client | 1 | 7 |  |
| B142 | desktop/dashboard/component / context | 6 | 301 |  |
| B143 | desktop/dashboard/page | 1 | 124 |  |
| B144 | desktop/dashboard/shared utility / configuration | 1 | 6 |  |
| B145 | desktop/dashboard/types | 1 | 18 |  |
| B146 | desktop/definitions/API client | 1 | 47 |  |
| B147 | desktop/definitions/component / context | 3 | 52 |  |
| B148 | desktop/definitions/page | 5 | 255 |  |
| B149 | desktop/definitions/types | 1 | 61 |  |
| B150 | desktop/einvoice/API client | 1 | 31 |  |
| B151 | desktop/einvoice/component / context | 1 | 121 |  |
| B152 | desktop/einvoice/page | 1 | 275 |  |
| B153 | desktop/einvoice/types | 1 | 31 |  |
| B154 | desktop/hks/API client | 1 | 54 |  |
| B155 | desktop/hks/page | 3 | 561 |  |
| B156 | desktop/hks/types | 1 | 66 |  |
| B157 | desktop/inventory/API client | 1 | 44 |  |
| B158 | desktop/inventory/component / context | 5 | 135 |  |
| B159 | desktop/inventory/page | 10 | 674 |  |
| B160 | desktop/inventory/types | 1 | 181 |  |
| B161 | desktop/main/Electron runtime | 1 | 219 |  |
| B162 | desktop/onboarding/API client | 1 | 12 |  |
| B163 | desktop/onboarding/page | 1 | 241 |  |
| B164 | desktop/onboarding/types | 1 | 8 |  |
| B165 | desktop/operational/API client | 1 | 17 |  |
| B166 | desktop/operational/component / context | 1 | 15 |  |
| B167 | desktop/operational/page | 2 | 76 |  |
| B168 | desktop/operational/types | 1 | 11 |  |
| B169 | desktop/parties/component / context | 1 | 101 |  |
| B170 | desktop/platform/API client | 1 | 52 |  |
| B171 | desktop/platform/component / context | 2 | 143 |  |
| B172 | desktop/platform/page | 8 | 515 |  |
| B173 | desktop/platform/shared utility / configuration | 2 | 28 |  |
| B174 | desktop/platform/types | 1 | 115 |  |
| B175 | desktop/preload/Electron runtime | 1 | 12 |  |
| B176 | desktop/products/API client | 1 | 20 |  |
| B177 | desktop/products/component / context | 3 | 53 |  |
| B178 | desktop/products/page | 1 | 60 |  |
| B179 | desktop/receiving/API client | 1 | 49 |  |
| B180 | desktop/receiving/component / context | 3 | 370 |  |
| B181 | desktop/receiving/page | 5 | 800 |  |
| B182 | desktop/receiving/shared utility / configuration | 1 | 4 |  |
| B183 | desktop/receiving/types | 1 | 187 |  |
| B184 | desktop/renderer/api/API client | 1 | 102 |  |
| B185 | desktop/renderer/auth/component / context | 1 | 156 |  |
| B186 | desktop/renderer/auth/types | 1 | 72 |  |
| B187 | desktop/renderer/component / context | 2 | 224 |  |
| B188 | desktop/renderer/routes/component / context | 2 | 185 |  |
| B189 | desktop/renderer/routes/page | 1 | 143 |  |
| B190 | desktop/renderer/routes/component / context | 3 | 162 |  |
| B191 | desktop/renderer/routes/shared utility / configuration | 1 | 27 |  |
| B192 | desktop/renderer/routes/hook | 1 | 29 |  |
| B193 | desktop/renderer/shared/component / context | 12 | 297 |  |
| B194 | desktop/renderer/shared/component / context | 5 | 208 |  |
| B195 | desktop/renderer/shared/shared utility / configuration | 6 | 194 |  |
| B196 | desktop/renderer/shared/component / context | 1 | 82 |  |
| B197 | desktop/renderer/shared/shared utility / configuration | 3 | 52 |  |
| B198 | desktop/renderer/shared/hook | 3 | 43 |  |
| B199 | desktop/renderer/shared/shared utility / configuration | 1 | 174 |  |
| B200 | desktop/renderer/shared utility / configuration | 1 | 105 |  |
| B201 | desktop/renderer/shortcuts/component / context | 1 | 128 |  |
| B202 | desktop/renderer/shortcuts/shared utility / configuration | 1 | 54 |  |
| B203 | desktop/renderer/styles/style | 1 | 1854 | Split single file into sections |
| B204 | desktop/renderer/types | 1 | 21 |  |
| B205 | desktop/reports/component / context | 2 | 18 |  |
| B206 | desktop/reports/page | 2 | 298 |  |
| B207 | desktop/reports/shared utility / configuration | 2 | 80 |  |
| B208 | desktop/sales/API client | 1 | 24 |  |
| B209 | desktop/sales/component / context | 3 | 412 |  |
| B210 | desktop/sales/page | 4 | 416 |  |
| B211 | desktop/sales/types | 1 | 144 |  |
| B212 | desktop/settlement/API client | 1 | 40 |  |
| B213 | desktop/settlement/page | 1 | 217 |  |
| B214 | desktop/settlement/types | 1 | 95 |  |
| B215 | desktop/shared/shared utility / configuration | 3 | 52 |  |
| B216 | desktop/subscription/API client | 1 | 22 |  |
| B217 | desktop/subscription/component / context | 1 | 6 |  |
| B218 | desktop/subscription/page | 1 | 222 |  |
| B219 | desktop/subscription/shared utility / configuration | 1 | 33 |  |
| B220 | desktop/subscription/types | 1 | 75 |  |
| B221 | desktop/support/page | 2 | 104 |  |
| B222 | desktop/support/shared utility / configuration | 1 | 40 |  |
| B223 | desktop/treasury/API client | 1 | 22 |  |
| B224 | desktop/treasury/component / context | 2 | 22 |  |
| B225 | desktop/treasury/page | 2 | 54 |  |
| B226 | desktop/treasury/types | 1 | 15 |  |
| B227 | desktop/users/API client | 1 | 22 |  |
| B228 | desktop/users/component / context | 3 | 29 |  |
| B229 | desktop/users/page | 6 | 200 |  |
| B230 | desktop/users/shared utility / configuration | 1 | 11 |  |
| B231 | desktop/users/types | 1 | 29 |  |
| B232 | auxiliary executable / build tooling | 2 | 210 |  |
| B233 | migration | 12 | 443 |  |
| B234 | migration | 12 | 823 |  |
| B235 | migration | 12 | 1643 |  |
| B236 | migration | 12 | 1603 |  |
| B237 | migration | 5 | 219 |  |
| B238 | operations / data tooling | 4 | 297 |  |
| B239 | repository configuration / asset | 12 | 0 |  |
| B240 | repository configuration / asset | 3 | 0 |  |
| B241 | runtime resource | 5 | 400 |  |
