# HKS contract matrix

## 1. Scope, evidence and authority

This document is the Phase 0 contract baseline for the three HKS SOAP services. No HKS runtime code was generated or added.

The task-referenced WSDL files were not present in the repository, ignored files, Desktop, Downloads, Documents, or elsewhere on the local drive under the expected names/extensions. To avoid reconstructing the contract from historical documents, the analysis read the three WSDLs directly from the Ministry replacement endpoints announced for HKS web services:

| Service | WSDL read on 2026-09-20 | SHA-256 of retrieved WSDL | Operations |
|---|---|---|---:|
| BildirimService | `https://ws.gtb.gov.tr:8443/HKSBildirimService?wsdl` | `7c980246e814a311edd1fbab9dcac321545b600e44bcf9fb1ab27989d791907d` | 10 |
| GenelService | `https://ws.gtb.gov.tr:8443/HKSGenelService?wsdl` | `8913f636eadc4a460f258f08e6d2da518bf16aa3d6a54fd592f6f7f844411e14` | 8 |
| UrunService | `https://ws.gtb.gov.tr:8443/HKSUrunService?wsdl` | `361be8200bf019c8724c7828ce95fb0d81408be4894e8118581d808c971d4316` | 6 |

Endpoint provenance: the official HKS announcement dated 12 March 2025 lists these three replacement service endpoints: [HAL KAYIT SİSTEMİ GÜNCELLEMESİ](https://www.hal.gov.tr/Sayfalar/HeberIcerik.aspx?lst=DuyurularListesi&rid=114).

The resulting 24 operation names exactly match the task scope. The live files also match the older official `singleWsdl` contracts structurally; the material transport difference is that the replacement service addresses are HTTPS. Because the intended task attachments could not be checksummed, byte-for-byte identity with those omitted copies is **UNKNOWN** and should be confirmed before generated bindings are frozen.

Historical developer PDFs were not used to fill contract gaps. A fact not represented by the current WSDL is labelled **UNKNOWN**, **REQUIRES OFFICIAL CONFIRMATION**, or **DEFERRED**.

## 2. Common SOAP and authentication contract

All 24 operations use SOAP 1.1, document/literal style over the SOAP HTTP transport. Each input is a single `BaseRequestMessageOf_*` body element. There is no WSDL-declared SOAP header, HTTP Basic authentication policy, WS-Security policy, login operation, token, or session identifier.

Every request wrapper has the same ordered body fields:

| Field | XSD type | XSD occurrence | Meaning |
|---|---|---|---|
| `Istek` | operation-specific DTO | `minOccurs=0`, `nillable=true` | Request payload; an empty DTO is still used by no-filter lookups. |
| `Password` | `xsd:string` | `minOccurs=0`, `nillable=true` | HKS credential sent in the SOAP message body. |
| `ServicePassword` | `xsd:string` | `minOccurs=0`, `nillable=true` | HKS service credential sent in the SOAP message body. |
| `UserName` | `xsd:string` | `minOccurs=0`, `nillable=true` | HKS username sent in the SOAP message body. |

The schema makes all four elements structurally optional. It does **not** prove that credentials or `Istek` may be omitted in a successful call. Runtime/business requiredness is **REQUIRES OFFICIAL CONFIRMATION**. In HAL ERP these three secrets must be supplied by the backend adapter, never by the desktop request.

Every response wrapper has:

| Field | XSD type | XSD occurrence | Meaning |
|---|---|---|---|
| `HataKodlari` | `ArrayOfErrorModel` | `0..1`, nillable | Zero or more `ErrorModel { HataKodu: int (0..1), Mesaj: string (0..1, nillable) }`. |
| `IslemKodu` | `xsd:string` | `0..1`, nillable | Opaque HKS operation/correlation code; semantics are **UNKNOWN**. |
| `Sonuc` | operation-specific response DTO | `0..1`, nillable | Operation result. Most result DTOs repeat `HataKodu` and `Mesaj`. |

Error handling must inspect both envelope `HataKodlari` and result-level `HataKodu`/`Mesaj`; the WSDL does not define success codes, precedence, partial-success rules, or a SOAP fault catalogue. Those behaviours require read-only account verification and official confirmation.

Authentication is therefore message-level credential carriage protected by HTTPS transport. The WSDL proves neither account authorization scope nor whether one HKS account may be used concurrently by multiple products. It exposes no evidence of login/session locking.

## 3. Requiredness notation and risky types

`0..1/N` below means `minOccurs=0`, `maxOccurs=1`, `nillable=false`; `0..1/Y` means the element is also nillable; `0..*/Y` is a nillable collection entry with `maxOccurs=unbounded`. All named business fields in these WSDLs have `minOccurs=0`. That is schema optionality, not proof of business optionality.

| Wire type/use | HAL ERP representation | Decision |
|---|---|---|
| `xsd:double` quantities and prices/rüsum | `BigDecimal` in domain/database | Never use binary floating point as the source of truth. Prefer preserving the XML lexical value and constructing `BigDecimal` from it. Validate finite numeric wire values and apply a documented scale only after official precision rules are known. Convert to `double` only at the outbound SOAP edge if the binding requires it. |
| `xsd:long` künye numbers | opaque `String` external identifier | Künye is an identity, not an arithmetic value. Do not model it as a database `bigint`; validate the current decimal/`long` wire restriction in the adapter. Leading-zero behaviour and positivity are **UNKNOWN**. |
| `xsd:int` HKS IDs | adapter `Integer`; persistent canonical `String external_id` plus dataset/type | These are external lookup identities. They must not become Java enums or HAL primary keys. Canonical text prevents the persistence design from depending on a future provider numeric scheme. |
| `xsd:string` `UniqueId` | opaque `String` | The WSDL does not declare UUID format, length, uniqueness scope, or idempotency semantics. |
| `xsd:dateTime` | raw lexical evidence plus parsed `OffsetDateTime`/`Instant` when a zone is present | XSD permits timezone-less values. The assumed zone, filter inclusivity, and server timezone are **REQUIRES OFFICIAL CONFIRMATION**. |
| `DogumTarihi: xsd:string` | protected string/value object | Date format is not constrained by the WSDL. Do not silently parse with a guessed pattern. |
| TCKN/VKN, document, plate, phone | strings/value objects | They are identifiers; preserve formatting and redact/tokenize in logs. WSDL supplies no length or pattern facets. |
| omitted primitive (`int`, `long`, `double`, `boolean`, `dateTime`) | nullable adapter field | Omission must remain distinguishable from `0`, `false`, or an epoch/default value. Generated primitive defaults must not be accepted as proof that HKS returned a real value. |
| arrays | immutable lists; distinguish absent from empty at adapter boundary | Arrays and elements are nillable. Null items should be rejected/quarantined as malformed evidence, not silently materialized. |

## 4. Operation overview

| # | Service | Operation | Classification | Primary HAL ERP use | First phase |
|---:|---|---|---|---|---|
| 1 | Bildirim | `BildirimServisBelgeTipleriListesi` | REFERENCE | Document type lookup | 2 |
| 2 | Bildirim | `BildirimServisBildirimEtiket` | READ | Incoming/label investigation | 2 adapter, 3 UI |
| 3 | Bildirim | `BildirimServisBildirimKaydet` | WRITE | Submit notifications | 4 |
| 4 | Bildirim | `BildirimServisBildirimTurleri` | REFERENCE | Notification-type lookup | 2 |
| 5 | Bildirim | `BildirimServisBildirimcininYaptigiBildirimListesi` | READ | Outgoing history/reconciliation | 2 |
| 6 | Bildirim | `BildirimServisBildirimciyeYapilanBildirimListesi` | READ | HKS'den Gelenler | 2 adapter, 3 UI |
| 7 | Bildirim | `BildirimServisKayitliKisiSorgu` | READ | Person/party validation | 2 |
| 8 | Bildirim | `BildirimServisReferansKunyeler` | READ | Select/reconcile source künye | 2 |
| 9 | Bildirim | `BildirimServisSifatListesi` | REFERENCE | Role/sıfat lookup | 2 |
| 10 | Bildirim | `BildirimServisTopluKunye` | READ | Vehicle/document batch intake | 2 adapter, 3 UI |
| 11 | Genel | `GenelServisIller` | REFERENCE | Province lookup | 2 |
| 12 | Genel | `GenelServisIlceler` | REFERENCE | District lookup | 2 |
| 13 | Genel | `GenelServisBeldeler` | REFERENCE | Town lookup | 2 |
| 14 | Genel | `GenelServisUlkeler` | REFERENCE | Country lookup | 2 |
| 15 | Genel | `GenelServisHalIciIsyeri` | READ | HKS workplace mapping | 2 |
| 16 | Genel | `GenelServisIsletmeTurleri` | REFERENCE | Destination business-type lookup | 2 |
| 17 | Genel | `GenelServisDepolar` | READ | HKS warehouse mapping | 2 |
| 18 | Genel | `GenelServisSubeler` | READ | HKS branch mapping | 2 |
| 19 | Ürün | `UrunServiceMalinNiteligi` | REFERENCE | Goods qualification lookup | 2 |
| 20 | Ürün | `UrunServiceUretimSekilleri` | REFERENCE | Production method lookup | 2 |
| 21 | Ürün | `UrunServiceUrunBirimleri` | REFERENCE | Product-unit lookup | 2 |
| 22 | Ürün | `UrunServiceUrunCinsleri` | REFERENCE | HKS variety/cins mapping | 2 |
| 23 | Ürün | `UrunServiceUrunMiktarBirimleri` | REFERENCE | Product-to-quantity-unit relation | 2 |
| 24 | Ürün | `UrunServiceUrunler` | REFERENCE | HKS product mapping | 2 |

`BildirimServisBildirimKaydet` is the only mutation exposed by this WSDL set. No cancellation, reversal, update, or login operation is present.

## 5. BildirimService — detailed matrix

All SOAPActions in this service begin with the literal namespace `http://www.gtb.gov.tr//WebServices/IBildirimService/` (including the double slash).

### 5.1 `BildirimServisBelgeTipleriListesi`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisBelgeTipleriListesi` |
| Request wrapper / DTO | `BaseRequestMessageOf_BelgeTipleriIstek` / `BelgeTipleriIstek` |
| Authentication | Common `Password`, `ServicePassword`, `UserName` body fields |
| Request DTO fields | Empty sequence |
| Response wrapper / DTO | `BaseResponseMessageOf_BelgeTipleriCevap` / `BelgeTipleriCevap` |
| Classification / phase | REFERENCE / Phase 2 |

`BelgeTipleriCevap` fields: `BelgeTipleri: ArrayOfBelgeTipiDTO (0..1/Y)`, `HataKodu: int (0..1/N)`, `Mesaj: string (0..1/Y)`. Each collection entry is `BelgeTipiDTO (0..*/Y)` with `BelgeTipiAdi: string (0..1/Y)` and `Id: int (0..1/N)`.

Dependencies and mapping: cache as `HKS_BELGE_TIPI`; reference `Id` from `MalinGidecekYerBilgileriDTO.BelgeTipi`, `TopluKunyeDTO.BelgeTipi`, and notification query results. Potential UI is HKS settings/reference health and later notification document selectors. Do not hardcode IDs. Risk: active/inactive flags, ordering, localization, and validity dates are absent.

### 5.2 `BildirimServisBildirimEtiket`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisBildirimEtiket` |
| Request wrapper / DTO | `BaseRequestMessageOf_BildirimEtiketIstek` / `BildirimEtiketIstek` |
| Authentication | Common body credentials |
| Response wrapper / DTO | `BaseResponseMessageOf_BildirimEtiketCevap` / `BildirimEtiketCevap` |
| Classification / phase | READ / Phase 2 adapter, Phase 3 UI |

Request fields:

| Field | Type | XSD occurrence | Dependency/meaning |
|---|---|---|---|
| `AracPlakaNo` | string | 0..1/Y | Vehicle plate filter |
| `BelgeNo` | string | 0..1/Y | Document number filter |
| `BildirimTarihi` | dateTime | 0..1/N | Notification date/time filter |
| `GidecekYerBeldeId` | int | 0..1/N | `GenelServisBeldeler` |
| `GidecekYerIlId` | int | 0..1/N | `GenelServisIller` |
| `GidecekYerIlceId` | int | 0..1/N | `GenelServisIlceler` |
| `MalinSahibiTcKimlikNo` | string | 0..1/Y | Owner/person identifier; despite the name, tax-number support is **UNKNOWN** |

`BildirimEtiketCevap` contains `HataKodu`, `Mesaj`, and `Kunyeler: ArrayOfBildirimEtiketDTO (0..1/Y)`. Each `BildirimEtiketDTO (0..*/Y)` has:

| Field | Type | Category |
|---|---|---|
| `IsletmeAdi` | string | workplace |
| `KayitTarihi` | dateTime | date/time |
| `MalinAdi` | string | product display |
| `MalinAlisFiyat` | double | money; map to `BigDecimal` |
| `MalinCinsAdi` | string | product variety display |
| `MalinKunyeNo` | long | künye identifier; persist as string |
| `MalinMiktar` | double | quantity; map to `BigDecimal` |
| `MiktarBirimAd` | string | unit display |
| `MiktarBirimId` | int | HKS unit identity |
| `UreticisininAdUnvani` | string | producer/person |
| `UretimSekliAdi` | string | production method display |
| `UretimSekliId` | int | production method identity |
| `UretimTarihi` | dateTime | production date/time |
| `UretimYeri` | string | production location display |

All entry fields are `minOccurs=0`; strings are nillable and primitives are not. Potential mapping is a read model/raw evidence source for `HksKunye`, product mapping, producer matching, and incoming verification—not automatic inventory. Exact query matching semantics and whether the call is safe for broad date-only searches are **UNKNOWN**.

### 5.3 `BildirimServisBildirimKaydet`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisBildirimKaydet` |
| Request wrapper / DTO | `BaseRequestMessageOf_ListOf_BildirimKayitIstek` / `ArrayOfBildirimKayitIstek` |
| Authentication | Common body credentials |
| Response wrapper / DTO | `BaseResponseMessageOf_ListOf_BildirimKayitCevap` / `ArrayOfBildirimKayitCevap` |
| Classification / phase | WRITE / Phase 4 only |

The request `Istek` is `ArrayOfBildirimKayitIstek (0..1/Y)` containing `BildirimKayitIstek (0..*/Y)`. One item has:

| Field | Type | XSD occurrence | Notes/dependency |
|---|---|---|---|
| `BildirimMalBilgileri` | `BildirimMalBilgileriDTO` | 0..1/Y | Product/quantity block below |
| `BildirimTuru` | int | 0..1/N | `BildirimServisBildirimTurleri` |
| `BildirimciBilgileri` | `BildirimciBilgileriDTO` | 0..1/Y | Reporting party role |
| `IkinciKisiBilgileri` | `IkinciKisiBilgileriDTO` | 0..1/Y | Counterparty/person block |
| `MalinGidecekYerBilgileri` | `MalinGidecekYerBilgileriDTO` | 0..1/Y | Destination/document/vehicle block |
| `ReferansBildirimKunyeNo` | long | 0..1/N | Reference künye; model as string self-reference |
| `UniqueId` | string | 0..1/Y | Caller correlation; idempotency guarantee is not defined |

`BildirimMalBilgileriDTO`:

| Field | Type | Dependency/category |
|---|---|---|
| `AnalizeGonderilecekMi` | boolean | regulatory option; meaning **REQUIRES OFFICIAL CONFIRMATION** |
| `GelenUlkeId` | int | `GenelServisUlkeler` |
| `MalinCinsiId` | int | `UrunServiceUrunCinsleri` |
| `MalinKodNo` | int | `UrunServiceUrunler` |
| `MalinMiktari` | double | quantity → `BigDecimal` |
| `MalinNiteligi` | int | `UrunServiceMalinNiteligi` |
| `MalinSatisFiyat` | double | money → `BigDecimal` |
| `MiktarBirimId` | int | `UrunServiceUrunMiktarBirimleri` |
| `UretimBeldeId` | int | `GenelServisBeldeler` |
| `UretimIlId` | int | `GenelServisIller` |
| `UretimIlceId` | int | `GenelServisIlceler` |
| `UretimSekli` | int | `UrunServiceUretimSekilleri` |

Every field above is `0..1/N`. Omission versus zero must be preserved.

`BildirimciBilgileriDTO` has only `KisiSifat: int (0..1/N)`, dependent on `BildirimServisSifatListesi`.

`IkinciKisiBilgileriDTO`:

| Field | Type | Occurrence | Notes |
|---|---|---|---|
| `AdSoyad` | string | 0..1/Y | Person/company display name |
| `CepTel` | string | 0..1/Y | PII |
| `DogumTarihi` | string | 0..1/Y | Format not constrained; PII |
| `Eposta` | string | 0..1/Y | PII |
| `KisiSifat` | int | 0..1/N | Dynamic sıfat ID |
| `TcKimlikVergiNo` | string | 0..1/Y | Regulatory person/business identifier |
| `YurtDisiMi` | boolean | 0..1/N | Omission distinct from false |

`MalinGidecekYerBilgileriDTO`:

| Field | Type | Dependency/category |
|---|---|---|
| `AracPlakaNo` | string | vehicle |
| `BelgeNo` | string | document |
| `BelgeTipi` | int | document type lookup |
| `GidecekIsyeriId` | int | mapped HKS workplace/depot/branch |
| `GidecekUlkeId` | int | country lookup |
| `GidecekYerBeldeId` | int | town lookup |
| `GidecekYerIlId` | int | province lookup |
| `GidecekYerIlceId` | int | district lookup |
| `GidecekYerIsletmeTuruId` | int | business type lookup |

All destination fields are `minOccurs=0`; strings are nillable, numeric fields are non-nillable when present.

The response `Sonuc` is `ArrayOfBildirimKayitCevap (0..1/Y)` with `BildirimKayitCevap (0..*/Y)`:

| Field | Type | Domain category |
|---|---|---|
| `AracPlakaNo` | string | vehicle |
| `BelgeNo` | string | document |
| `BelgeTipi` | int | document type |
| `HataKodu` | int | item-level error |
| `KayitTarihi` | dateTime | HKS record time |
| `MalinCinsiId` | int | product cins |
| `MalinKodNo` | int | product |
| `MalinMiktari` | double | quantity → `BigDecimal` |
| `MalinSahibAdi` | string | owner/person |
| `Mesaj` | string | item-level message |
| `MiktarBirimId` | int | quantity unit |
| `RusumMiktari` | double | statutory amount → `BigDecimal`; not generic `MARKET_FEE` |
| `UniqueId` | string | caller/HKS correlation |
| `UreticisininAdUnvani` | string | producer display |
| `UretimBeldeId` / `UretimIlId` / `UretimIlceId` | int | production location |
| `UretimSekli` | int | production method |
| `YeniKunyeNo` | long | new external künye; persist as string |

All response item fields are `minOccurs=0`; strings are nillable and primitives are non-nillable when present. HAL mapping is `HksNotification` + attempt/result + resulting `HksKunye`; it must not directly mutate a `Lot`. Candidate screens are a future notification queue, attempt/reconciliation detail, and manual review. Batch maximum, ordering, per-item response matching, transaction atomicity, retry safety, and `UniqueId` idempotency are **REQUIRES OFFICIAL CONFIRMATION**.

### 5.4 `BildirimServisBildirimTurleri`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisBildirimTurleri` |
| Request wrapper / DTO | `BaseRequestMessageOf_BildirimTurleriIstek` / empty `BildirimTurleriIstek` |
| Response wrapper / DTO | `BaseResponseMessageOf_BildirimTurleriCevap` / `BildirimTurleriCevap` |
| Authentication | Common body credentials |
| Classification / phase | REFERENCE / Phase 2 |

Response fields: `BildirimTurleri: ArrayOfBildirimTuruDTO (0..1/Y)`, `HataKodu: int (0..1/N)`, `Mesaj: string (0..1/Y)`. Entry fields are `BildirimTuruAdi: string (0..1/Y)` and `Id: int (0..1/N)`. Store as dynamic `HKS_BILDIRIM_TURU`; use in notification commands and read models. Numeric meanings and legal transition rules are not in the WSDL.

### 5.5 `BildirimServisBildirimcininYaptigiBildirimListesi`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisBildirimcininYaptigiBildirimListesi` |
| Request wrapper / DTO | `BaseRequestMessageOf_BildirimSorguIstek` / `BildirimSorguIstek` |
| Response wrapper / DTO | `BaseResponseMessageOf_BildirimSorguCevap` / `BildirimSorguCevap` |
| Authentication | Common body credentials |
| Classification / phase | READ / Phase 2 |

Request fields:

| Field | Type | Occurrence | Notes |
|---|---|---|---|
| `BaslangicTarihi` | dateTime | 0..1/N | Range start |
| `BitisTarihi` | dateTime | 0..1/N | Range end |
| `KalanMiktariSifirdanBuyukOlanlar` | boolean | 0..1/N | Remaining-positive filter |
| `KunyeNo` | long | 0..1/N | External identifier |
| `KunyeTuru` | int | 0..1/N | Lookup source not exposed by name; **UNKNOWN** |
| `Sifat` | int | 0..1/N | Sıfat lookup |
| `UniqueId` | string | 0..1/Y | Correlation filter |

`BildirimSorguCevap` has `Bildirimler: ArrayOfBildirimSorguDTO`, `HataKodu`, and `Mesaj`. Each `BildirimSorguDTO` contains the exact fields below; every field is `minOccurs=0`:

| Field group | Fields and wire types |
|---|---|
| Status/identity | `AnalizStatus:boolean`, `BildirimTuru:int`, `KunyeNo:long`, `UniqueId:string`, `Sifat:int` |
| Date/quantity/money | `BildirimTarihi:dateTime`, `KalanMiktar:double`, `MalinMiktari:double`, `MalinSatisFiyati:double`, `RusumMiktari:double` |
| Vehicle/document | `AracPlakaNo:string`, `BelgeNo:string`, `BelgeTipi:int` |
| Parties | `BildirimciTcKimlikVergiNo:string`, `MalinSahibiTcKimlikVergiNo:string`, `UreticiTcKimlikVergiNo:string` |
| Destination | `GidecekIsyeriId:int`, `GidecekYerTuruId:int` |
| Product/reference | `MalinAdi:string`, `MalinCinsKodNo:int`, `MalinCinsi:string`, `MalinKodNo:int`, `MalinTuru:string`, `MalinTuruKodNo:int`, `MiktarBirimId:int`, `MiktarBirimiAd:string` |

Strings are nillable; primitives are non-nillable when present. All doubles map to `BigDecimal`; künye maps to string. Use this operation for outbound history, timeout reconciliation by `UniqueId`, drift detection, and support UI. The WSDL does not prove that `UniqueId` is unique or that this query is immediately consistent.

### 5.6 `BildirimServisBildirimciyeYapilanBildirimListesi`

Contract shape is identical to section 5.5 (`BaseRequestMessageOf_BildirimSorguIstek` → `BaseResponseMessageOf_BildirimSorguCevap`) except for SOAPAction:

`http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisBildirimciyeYapilanBildirimListesi`

Classification is READ. Phase 2 implements and verifies it; Phase 3 exposes it as **HKS'den Gelenler**. Map results to tenant-scoped remote notification snapshots and draft inbound shipments. Do not complete inventory from this response. The WSDL does not prove a universal notification deduplication key: within organization/account and source operation, use `UniqueId` as the strongest notification-correlation candidate when present, use `KunyeNo` as the regulatory-identity key rather than assuming it identifies one notification, and retain a content fingerprint/observation when facts conflict. Document/plate/date are grouping attributes only, never sole identity. Whether the returned `KalanMiktar` is authoritative at query time and whether all inbound notification types appear is **REQUIRES OFFICIAL CONFIRMATION**.

### 5.7 `BildirimServisKayitliKisiSorgu`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisKayitliKisiSorgu` |
| Request wrapper / DTO | `BaseRequestMessageOf_KayitliKisiSorguIstek` / `KayitliKisiSorguIstek` |
| Response wrapper / DTO | `BaseResponseMessageOf_KayitliKisiSorguCevap` / `KayitliKisiSorguCevap` |
| Classification / phase | READ / Phase 2 |

Request: `TcKimlikVergiNolar: ArrayOfstring (0..1/Y)` containing `string (0..*/Y)`. Response: `HataKodu`, `Mesaj`, and `TcKimlikVergiNolar: ArrayOfKayitliKisiSorguDTO (0..1/Y)`. Each response entry has `KayitliKisiMi:boolean (0..1/N)`, `Sifatlari:ArrayOfint (0..1/Y; int entries 0..*)`, and `TcKimlikVergiNo:string (0..1/Y)`.

Map to a transient validation result or short-lived, PII-protected cache; do not overwrite Producer/Customer automatically. Candidate UI is HKS party validation in definitions and inbound review. Request/response maximum list size, ordering, and rate limits are **UNKNOWN**.

### 5.8 `BildirimServisReferansKunyeler`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisReferansKunyeler` |
| Request wrapper / DTO | `BaseRequestMessageOf_ReferansKunyeIstek` / `ReferansKunyeIstek` |
| Response wrapper / DTO | `BaseResponseMessageOf_ReferansKunyeCevap` / `ReferansKunyeCevap` |
| Classification / phase | READ / Phase 2 |

Request fields are `BaslangicTarihi:dateTime`, `BitisTarihi:dateTime`, `KalanMiktariSifirdanBuyukOlanlar:boolean`, `KisiSifat:int`, `KunyeNo:long`, `MalinSahibiTcKimlikVergiNo:string`, and `UrunId:int`; all are `minOccurs=0`, and only the string is nillable.

Response has `HataKodu`, `Mesaj`, and `ReferansKunyeler: ArrayOfReferansKunyeDTO`. `ReferansKunyeDTO` contains:

| Field group | Fields and wire types |
|---|---|
| Status/identity | `AnalizStatus:boolean`, `BildirimTuru:int`, `KunyeNo:long` |
| Date/quantity | `BildirimTarihi:dateTime`, `KalanMiktar:double`, `MalinMiktari:double` |
| Vehicle/document | `AracPlakaNo:string`, `BelgeNo:string`, `BelgeTipi:int` |
| Parties | `BildirimciTcKimlikVergiNo:string`, `MalinSahibiTcKimlikVergiNo:string`, `UreticiTcKimlikVergiNo:string` |
| Destination | `GidecekIsyeriId:int`, `GidecekYerTuruId:int` |
| Product/reference | `MalinAdi:string`, `MalinCinsKodNo:int`, `MalinCinsi:string`, `MalinKodNo:int`, `MalinTuru:string`, `MalinTuruKodNo:int`, `MiktarBirimId:int`, `MiktarBirimiAd:string` |

All fields are `minOccurs=0`; strings are nillable. Use for source-künye selection and reconciliation, not as a physical stock list. Potential mapping is `HksKunye` + observation + reference relation. Range limits, pagination, and the definition of an eligible reference are absent.

### 5.9 `BildirimServisSifatListesi`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisSifatListesi` |
| Request wrapper / DTO | `BaseRequestMessageOf_SifatIstek` / empty `SifatIstek` |
| Response wrapper / DTO | `BaseResponseMessageOf_SifatCevap` / `SifatCevap` |
| Classification / phase | REFERENCE / Phase 2 |

Response fields are `HataKodu`, `Mesaj`, and `Sifatlar: ArrayOfSifatDTO`; each entry has `Id:int (0..1/N)` and `SifatAdi:string (0..1/Y)`. Map to dynamic `HKS_SIFAT`, used for notifier/counterparty filters and requests. It is not `ProducerType`; `INDIVIDUAL`/`COMPANY` must remain independent.

### 5.10 `BildirimServisTopluKunye`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IBildirimService/BildirimServisTopluKunye` |
| Request wrapper / DTO | `BaseRequestMessageOf_TopluKunyeIstek` / `TopluKunyeIstek` |
| Response wrapper / DTO | `BaseResponseMessageOf_TopluKunyeCevap` / `TopluKunyeCevap` |
| Classification / phase | READ / Phase 2 adapter, Phase 3 UI |

Request fields: `AracPlakaNo:string (0..1/Y)`, `BelgeNo:string (0..1/Y)`, `BildirimTarihi:dateTime (0..1/N)`.

Response fields: `HataKodu`, `Mesaj`, `Kunyeler:ArrayOfTopluKunyeDTO`. Each `TopluKunyeDTO` has:

| Field | Type | Category |
|---|---|---|
| `AracPlakaNo` | string | vehicle |
| `BelgeNo` | string | document |
| `BelgeTipi` / `BelgeTipiAdi` | int / string | document type identity/display |
| `Bildirimci` | string | notifier display |
| `GidecekYerIsletenTcKimlikVergiNo` | string | destination operator |
| `KayitTarihi` | dateTime | record time |
| `MalinAdi` | string | product display |
| `MalinKunyeNo` | long | künye → string |
| `MalinMiktar` | double | quantity → `BigDecimal` |
| `MalinSahibAdi` / `MalinSahibiTcVergiNo` | string / string | owner |
| `MiktarBirimAd` / `MiktarBirimId` | string / int | unit |
| `Nereden` / `Nereye` | string / string | route displays |
| `TcKimlikVergiNo` | string | party identifier |

All fields are `minOccurs=0`; strings are nillable. This is the primary vehicle/document grouping read for Toplu Mal Kabul. Grouping is not identity: the same plate/document/date may return multiple künye rows and can be reused. Persist each external künye/remote record independently and create a local draft batch only after the operator selects and verifies rows.

## 6. GenelService — detailed matrix

All SOAPActions begin with `http://www.gtb.gov.tr//WebServices/IGenelService/`. Unless stated otherwise, result DTOs contain `HataKodu:int (0..1/N)`, `Mesaj:string (0..1/Y)`, and the named array. All operations use the common body credentials.

### 6.1 `GenelServisIller`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisIller` |
| Request | `BaseRequestMessageOf_IllerIstek` → empty `IllerIstek` |
| Response | `BaseResponseMessageOf_IllerCevap` → `IllerCevap` |
| Result collection | `Iller: ArrayOfIlDTO (0..1/Y)`; entry `IlDTO (0..*/Y)` = `Id:int (0..1/N)`, `IlAdi:string (0..1/Y)` |
| Classification / phase | REFERENCE / Phase 2 |

Mapping: global-looking HKS province reference, initially cached per HKS account because account-independent visibility is not proven. Used by notification production/destination locations and HKS workplace mapping. It does not replace free-text `Branch.city` in Phase 1; a later explicit mapping prevents destructive normalization.

### 6.2 `GenelServisIlceler`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisIlceler` |
| Request | `BaseRequestMessageOf_IlcelerIstek` → `IlcelerIstek { IlId:int (0..1/N) }` |
| Response | `BaseResponseMessageOf_IlcelerCevap` → `IlcelerCevap` |
| Result collection | `Ilceler: ArrayOfIlceDTO`; entry `IlceDTO` = `Id:int`, `IlceAdi:string` with the common occurrence rules |
| Classification / phase | REFERENCE / Phase 2 |

Dependency: parent `IlId` from `GenelServisIller`. The response does not echo `IlId`, so the synchronizer must persist the request parent alongside returned entries. HAL mapping and risk are otherwise the same as provinces.

### 6.3 `GenelServisBeldeler`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisBeldeler` |
| Request | `BaseRequestMessageOf_BeldelerIstek` → `BeldelerIstek { IlceId:int (0..1/N) }` |
| Response | `BaseResponseMessageOf_BeldelerCevap` → `BeldelerCevap` |
| Result collection | `Beldeler: ArrayOfBeldeDTO`; entry `BeldeDTO` = `BeldeAdi:string`, `Id:int` |
| Classification / phase | REFERENCE / Phase 2 |

Dependency: parent `IlceId` from `GenelServisIlceler`; the response does not echo it. Use for HKS production/destination/workplace mapping. Deletion/inactivation semantics are not exposed.

### 6.4 `GenelServisUlkeler`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisUlkeler` |
| Request | `BaseRequestMessageOf_UlkelerIstek` → empty `UlkelerIstek` |
| Response | `BaseResponseMessageOf_UlkelerCevap` → `UlkelerCevap` |
| Result collection | `Ulkeler: ArrayOfUlkeDTO`; entry `UlkeDTO` = `Id:int`, `UlkeAdi:string` |
| Classification / phase | REFERENCE / Phase 2 |

Used by `GelenUlkeId` and `GidecekUlkeId`. No ISO code is present, so an HKS country must not be joined to another country catalogue by display name alone.

### 6.5 `GenelServisHalIciIsyeri`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisHalIciIsyeri` |
| Request | `BaseRequestMessageOf_HalIciIsyeriIstek` → `HalIciIsyeriIstek { TcKimlikVergiNo:string (0..1/Y) }` |
| Response | `BaseResponseMessageOf_HalIciIsyeriCevap` → `HalIciIsyeriCevap` |
| Classification / phase | READ / Phase 2 |

`Isyerleri: ArrayOfHalIciIsyeriDTO (0..1/Y)` entries contain `HalAdi:string`, `HalId:int`, `Id:int`, `IsyeriAdi:string`, and `TcKimlikVergiNo:string`, all `minOccurs=0` (strings nillable).

Potential mapping is `HksWorkplaceMapping` between an HKS account/legal identity and a HAL ERP branch, not a replacement for `Branch`. Candidate UI is HKS Settings → Workplace mappings. The WSDL does not define whether multiple local branches may map to one external workplace, whether `Id` is globally unique, or whether the tax number must equal the credential owner.

### 6.6 `GenelServisIsletmeTurleri`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisIsletmeTurleri` |
| Request | `BaseRequestMessageOf_IsletmeTurleriIstek` → empty `IsletmeTurleriIstek` |
| Response | `BaseResponseMessageOf_IsletmeTurleriCevap` → `IsletmeTurleriCevap` |
| Result collection | `IsletmeTurleri: ArrayOfIsletmeTuruDTO`; entry = `Id:int`, `IsletmeTuruAdi:string` |
| Classification / phase | REFERENCE / Phase 2 |

Used by `GidecekYerIsletmeTuruId` and returned `IsyeriTuru`. Do not use this dataset as the HAL trader/commission-agent accounting model: it is an external dynamic lookup and its legal semantics are not declared in the WSDL.

### 6.7 `GenelServisDepolar`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisDepolar` |
| Request | `BaseRequestMessageOf_DepolarIstek` → `DepolarIstek { TcKimlikVergiNo:string (0..1/Y) }` |
| Response | `BaseResponseMessageOf_DepolarCevap` → `DepolarCevap` |
| Classification / phase | READ / Phase 2 |

`Depolar: ArrayOfDepoDTO` entries contain `Adres:string`, `BeldeId:int`, `DepoAdi:string`, `Halicimi:boolean`, `Id:int`, `IlId:int`, `IlceId:int`; all are `minOccurs=0`, only strings are nillable.

Map selected rows to `HksWorkplaceMapping` with external type `DEPO`, optionally linked to a HAL ERP branch. The current repository has no warehouse entity separate from branch, so creating a generic HAL warehouse solely to mirror this call is **DEFERRED**. `Halicimi` is external metadata; it does not itself establish statutory rüsum treatment.

### 6.8 `GenelServisSubeler`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IGenelService/GenelServisSubeler` |
| Request | `BaseRequestMessageOf_SubelerIstek` → `SubelerIstek { TcKimlikVergiNo:string (0..1/Y) }` |
| Response | `BaseResponseMessageOf_SubelerCevap` → `SubelerCevap` |
| Classification / phase | READ / Phase 2 |

`Subeler: ArrayOfSubeDTO` entries contain `Adres:string`, `BeldeId:int`, `Id:int`, `IlId:int`, `IlceId:int`, `IsyeriTuru:int`, `SubeAdi:string`; common occurrence rules apply.

Map to an explicit external-to-local `HksWorkplaceMapping`; never assume HKS `SubeDTO.Id` equals HAL ERP `Branch.id`. External branch results are account/identity filtered and therefore tenant-scoped cache data.

## 7. UrunService — detailed matrix

All SOAPActions begin with `http://www.gtb.gov.tr//WebServices/IUrunService/`. All use common body credentials and common envelope errors.

### 7.1 `UrunServiceMalinNiteligi`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IUrunService/UrunServiceMalinNiteligi` |
| Request | `BaseRequestMessageOf_MalinNiteligiIstek` → empty `MalinNiteligiIstek` |
| Response | `BaseResponseMessageOf_MalinNiteligiCevap` → `MalinNiteligiCevap` |
| Result collection | `MalinNitelikleri: ArrayOfMalinNiteligiDTO`; entry = `Id:int`, `MalinNiteligiAdi:string` |
| Classification / phase | REFERENCE / Phase 2 |

Cache as `HKS_MALIN_NITELIGI`, used by `BildirimMalBilgileriDTO.MalinNiteligi`. Do not encode values as Java enums; validity and legal meaning are external.

### 7.2 `UrunServiceUretimSekilleri`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IUrunService/UrunServiceUretimSekilleri` |
| Request | `BaseRequestMessageOf_UretimSekilleriIstek` → empty `UretimSekilleriIstek` |
| Response | `BaseResponseMessageOf_UretimSekilleriCevap` → `UretimSekilleriCevap` |
| Result collection | `UretimSekilleri: ArrayOfUretimSekliDTO`; entry = `Id:int`, `UretimSekliAdi:string` |
| Classification / phase | REFERENCE / Phase 2 |

Cache as `HKS_URETIM_SEKLI`, referenced by notification writes, labels, and product-cins metadata. It must remain external regulatory reference data, not a hardcoded product attribute enum.

### 7.3 `UrunServiceUrunBirimleri`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IUrunService/UrunServiceUrunBirimleri` |
| Request | `BaseRequestMessageOf_UrunBirimleriIstek` → empty `UrunBirimleriIstek` |
| Response | `BaseResponseMessageOf_UrunBirimleriCevap` → `UrunBirimleriCevap` |
| Result collection | `UrunBirimleri: ArrayOfUrunBirimiDTO`; entry = `Id:int`, `UrunBirimAdi:string` |
| Classification / phase | REFERENCE / Phase 2 |

The WSDL does not show any direct use of `UrunBirimiDTO.Id` in the other 23 contracts, while `MiktarBirimId` is used for notification quantities. The relationship/difference between product unit and quantity unit is **REQUIRES OFFICIAL CONFIRMATION**. Do not merge this dataset into HAL `UnitOfMeasure` by display name.

### 7.4 `UrunServiceUrunCinsleri`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IUrunService/UrunServiceUrunCinsleri` |
| Request | `BaseRequestMessageOf_UrunCinsleriIstek` → `UrunCinsleriIstek { UrunId:int (0..1/N) }` |
| Response | `BaseResponseMessageOf_UrunCinsleriCevap` → `UrunCinsleriCevap` |
| Classification / phase | REFERENCE / Phase 2 |

`UrunCinsleri: ArrayOfUrunCinsiDTO` entries contain:

| Field | Type/occurrence | Mapping |
|---|---|---|
| `Id` | int, 0..1/N | external cins ID |
| `Ithalmi` | boolean, 0..1/N | external import flag |
| `UretimSekliId` | int, 0..1/N | dynamic production-method reference |
| `UrunCinsiAdi` | string, 0..1/Y | display name |
| `UrunId` | int, 0..1/N | HKS parent product ID |
| `UrunKodu` | string, 0..1/Y | external product/cins code |

This is the principal mapping source for existing `OfficialProductVariant`. Existing `HKS_TEBLIG:*` source keys are deterministic identities of a reviewed appendix and explicitly are not service IDs. `HksProductMapping` must link actual HKS `UrunId`/cins `Id`/`UrunKodu` to `OfficialProduct`/`OfficialProductVariant`, preserving the official catalogue rather than duplicating it. Automated name-only matching is unsafe; use normalized suggestions plus administrator approval.

### 7.5 `UrunServiceUrunMiktarBirimleri`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IUrunService/UrunServiceUrunMiktarBirimleri` |
| Request | `BaseRequestMessageOf_UrunMiktarBirimleriIstek` → empty `UrunMiktarBirimleriIstek` |
| Response | `BaseResponseMessageOf_UrunMiktarBirimleriCevap` → `UrunMiktarBirimleriCevap` |
| Classification / phase | REFERENCE / Phase 2 |

`UrunMiktarBirimleri: ArrayOfUrunMiktarBirimleriDTO`; each entry has `MiktarBirimAd:string (0..1/Y)`, `MiktarBirimId:int (0..1/N)`, and `UrunId:int (0..1/N)`.

This is a product-to-allowed-quantity-unit relation, not merely a unit list. Persist the composite external relation `(UrunId, MiktarBirimId)` and map explicitly to HAL `UnitOfMeasure` plus any future conversion rule. Existing official `notificationUnit` text (`Kg`, `Adet`, `Bağ`) is useful matching evidence but is not an HKS service ID. Unit conversions and accepted scale are **UNKNOWN**.

### 7.6 `UrunServiceUrunler`

| Contract item | Value |
|---|---|
| SOAPAction | `http://www.gtb.gov.tr//WebServices/IUrunService/UrunServiceUrunler` |
| Request | `BaseRequestMessageOf_UrunlerIstek` → empty `UrunlerIstek` |
| Response | `BaseResponseMessageOf_UrunlerCevap` → `UrunlerCevap` |
| Result collection | `Urunler: ArrayOfUrunDTO`; entry = `Id:int`, `UrunAdi:string` |
| Classification / phase | REFERENCE / Phase 2 |

Map actual `UrunDTO.Id` to existing global `OfficialProduct` through `HksProductMapping`. Tenant `Product` already links to `OfficialProductVariant`, so notification selection can traverse `Product → OfficialProductVariant → HksProductMapping`; no parallel HKS product catalogue should be introduced.

## 8. Cross-contract reference dependency map

| Request/result field | Authoritative lookup operation |
|---|---|
| `BildirimTuru` | `BildirimServisBildirimTurleri` |
| `KisiSifat`, `Sifat` | `BildirimServisSifatListesi` |
| `BelgeTipi` | `BildirimServisBelgeTipleriListesi` |
| `GelenUlkeId`, `GidecekUlkeId` | `GenelServisUlkeler` |
| province/district/town IDs | `GenelServisIller` → `GenelServisIlceler` → `GenelServisBeldeler` |
| `GidecekYerIsletmeTuruId`, `IsyeriTuru` | `GenelServisIsletmeTurleri` |
| `GidecekIsyeriId` | account-specific `GenelServisHalIciIsyeri`, `GenelServisDepolar`, or `GenelServisSubeler`; exact selection rules **UNKNOWN** |
| `MalinKodNo`, `UrunId` | `UrunServiceUrunler` |
| `MalinCinsiId`, `MalinCinsKodNo` | `UrunServiceUrunCinsleri` |
| `MiktarBirimId` | `UrunServiceUrunMiktarBirimleri` |
| `UretimSekli` | `UrunServiceUretimSekilleri` |
| `MalinNiteligi` | `UrunServiceMalinNiteligi` |
| product-unit display | `UrunServiceUrunBirimleri`; connection to notification quantity units is **UNKNOWN** |

## 9. Read-only enforcement matrix

| Operation group | Allowed in Phase 2 READ_ONLY mode? | Notes |
|---|---:|---|
| All GenelService operations | Yes | Reference/account-scoped reads. Start with no-filter reference calls, then scoped workplace reads. |
| All UrunService operations | Yes | Reference reads; child calls must use IDs returned by parent datasets. |
| Belge types, notification types, sıfat | Yes | Lowest-risk reference verification set. |
| Registered-person query | Yes, controlled | Contains PII; use explicit test identifiers and do not retain full raw values unnecessarily. |
| Reference künye and two notification-list operations | Yes, controlled | Real business/regulatory data; tenant scope, narrow date range, and redaction required. |
| Toplu künye and label query | Yes, controlled | Read contract, but query semantics/range requirements need account testing. |
| `BildirimServisBildirimKaydet` | **No** | Adapter allowlist, runtime account mode, worker configuration, and transport interceptor must all reject it in Phase 2. |

The WSDL classifies request/response shape only. “Read” means no mutation is evident from the operation name and output contract; server-side access logging or policy consequences are outside the WSDL and remain **UNKNOWN**.

## 10. Contract risks that directly shape implementation

1. Every business field is XSD-optional, but primitive elements cannot be nil when present. Generated Java primitives can collapse absent to zero/false. Binding DTOs must use nullable wrappers or retain element-presence metadata.
2. `xsd:double` is used for regulatory quantities, sale/purchase price, and rüsum. HAL ERP must retain `BigDecimal`; no `double` may enter domain or persistence calculations.
3. Künye is `xsd:long` on the wire but must remain an opaque external string internally. `UniqueId` is an opaque string, not necessarily a UUID.
4. `BildirimKaydet` accepts a list and returns a list, but no maximum, atomicity, ordering, or item matching rule is defined. Phase 4 should default to one logical notification per call until officially verified.
5. The response has envelope errors and nested/item errors. Success policy cannot be inferred from HTTP 200.
6. The WSDL exposes no pagination for notification/relationship queries. Date-window limits, response caps, and throttling are **REQUIRES OFFICIAL CONFIRMATION**.
7. There is no cancellation/reversal operation in these 24 operations. A local reversal must not be described as an HKS reversal until an official contract/process is supplied.
8. The HTTPS service addresses changed while SOAPAction namespaces did not. Endpoint and SOAPAction must be configured separately and contract-tested.
9. WSDL presence of body credentials does not establish legal sharing/concurrent-use policy for one account, nor its company/branch scope.
10. Dynamic lookup IDs have no active/version dates. Synchronization must retain last-seen history and must not delete referenced values merely because a refresh omits them.
