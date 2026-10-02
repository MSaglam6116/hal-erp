package com.halerp.backend.hks.integration.contract;

import java.util.Arrays;
import java.util.Optional;

/** Reviewed operation catalogue pinned to the Phase 0 WSDL snapshots. */
public enum HksOperation {
    BILDIRIM_BELGE_TIPLERI(HksService.BILDIRIM, "BildirimServisBelgeTipleriListesi", "BelgeTipleriIstek", "BelgeTipleri", HksOperationClassification.REFERENCE, "BELGE_TIPLERI"),
    BILDIRIM_ETIKET(HksService.BILDIRIM, "BildirimServisBildirimEtiket", "BildirimEtiketIstek", "Kunyeler", HksOperationClassification.READ, null),
    BILDIRIM_KAYDET(HksService.BILDIRIM, "BildirimServisBildirimKaydet", "ArrayOfBildirimKayitIstek", null, HksOperationClassification.WRITE, null),
    BILDIRIM_TURLERI(HksService.BILDIRIM, "BildirimServisBildirimTurleri", "BildirimTurleriIstek", "BildirimTurleri", HksOperationClassification.REFERENCE, "BILDIRIM_TURLERI"),
    BILDIRIMCININ_YAPTIGI(HksService.BILDIRIM, "BildirimServisBildirimcininYaptigiBildirimListesi", "BildirimSorguIstek", "Bildirimler", HksOperationClassification.READ, null),
    BILDIRIMCIYE_YAPILAN(HksService.BILDIRIM, "BildirimServisBildirimciyeYapilanBildirimListesi", "BildirimSorguIstek", "Bildirimler", HksOperationClassification.READ, null),
    KAYITLI_KISI(HksService.BILDIRIM, "BildirimServisKayitliKisiSorgu", "KayitliKisiSorguIstek", "TcKimlikVergiNolar", HksOperationClassification.READ, null),
    REFERANS_KUNYELER(HksService.BILDIRIM, "BildirimServisReferansKunyeler", "ReferansKunyeIstek", "ReferansKunyeler", HksOperationClassification.READ, null),
    SIFAT_LISTESI(HksService.BILDIRIM, "BildirimServisSifatListesi", "SifatIstek", "Sifatlar", HksOperationClassification.REFERENCE, "SIFATLAR"),
    TOPLU_KUNYE(HksService.BILDIRIM, "BildirimServisTopluKunye", "TopluKunyeIstek", "Kunyeler", HksOperationClassification.READ, null),

    ILLER(HksService.GENEL, "GenelServisIller", "IllerIstek", "Iller", HksOperationClassification.REFERENCE, "ILLER"),
    ILCELER(HksService.GENEL, "GenelServisIlceler", "IlcelerIstek", "Ilceler", HksOperationClassification.REFERENCE, "ILCELER"),
    BELDELER(HksService.GENEL, "GenelServisBeldeler", "BeldelerIstek", "Beldeler", HksOperationClassification.REFERENCE, "BELDELER"),
    ULKELER(HksService.GENEL, "GenelServisUlkeler", "UlkelerIstek", "Ulkeler", HksOperationClassification.REFERENCE, "ULKELER"),
    HAL_ICI_ISYERI(HksService.GENEL, "GenelServisHalIciIsyeri", "HalIciIsyeriIstek", "Isyerleri", HksOperationClassification.READ, "HAL_ICI_ISYERLERI"),
    ISLETME_TURLERI(HksService.GENEL, "GenelServisIsletmeTurleri", "IsletmeTurleriIstek", "IsletmeTurleri", HksOperationClassification.REFERENCE, "ISLETME_TURLERI"),
    DEPOLAR(HksService.GENEL, "GenelServisDepolar", "DepolarIstek", "Depolar", HksOperationClassification.READ, "DEPOLAR"),
    SUBELER(HksService.GENEL, "GenelServisSubeler", "SubelerIstek", "Subeler", HksOperationClassification.READ, "SUBELER"),

    MALIN_NITELIGI(HksService.URUN, "UrunServiceMalinNiteligi", "MalinNiteligiIstek", "MalinNitelikleri", HksOperationClassification.REFERENCE, "MALIN_NITELIKLERI"),
    URETIM_SEKILLERI(HksService.URUN, "UrunServiceUretimSekilleri", "UretimSekilleriIstek", "UretimSekilleri", HksOperationClassification.REFERENCE, "URETIM_SEKILLERI"),
    URUN_BIRIMLERI(HksService.URUN, "UrunServiceUrunBirimleri", "UrunBirimleriIstek", "UrunBirimleri", HksOperationClassification.REFERENCE, "URUN_BIRIMLERI"),
    URUN_CINSLERI(HksService.URUN, "UrunServiceUrunCinsleri", "UrunCinsleriIstek", "UrunCinsleri", HksOperationClassification.REFERENCE, "URUN_CINSLERI"),
    URUN_MIKTAR_BIRIMLERI(HksService.URUN, "UrunServiceUrunMiktarBirimleri", "UrunMiktarBirimleriIstek", "UrunMiktarBirimleri", HksOperationClassification.REFERENCE, "URUN_MIKTAR_BIRIMLERI"),
    URUNLER(HksService.URUN, "UrunServiceUrunler", "UrunlerIstek", "Urunler", HksOperationClassification.REFERENCE, "URUNLER");

    private final HksService service;
    private final String operationName;
    private final String requestType;
    private final String resultCollection;
    private final HksOperationClassification classification;
    private final String dataset;

    HksOperation(HksService service, String operationName, String requestType, String resultCollection,
                 HksOperationClassification classification, String dataset) {
        this.service = service;
        this.operationName = operationName;
        this.requestType = requestType;
        this.resultCollection = resultCollection;
        this.classification = classification;
        this.dataset = dataset;
    }

    public HksService service() { return service; }
    public String operationName() { return operationName; }
    public String requestType() { return requestType; }
    public String resultCollection() { return resultCollection; }
    public HksOperationClassification classification() { return classification; }
    public String dataset() { return dataset; }
    public String soapAction() { return service.action(operationName); }
    public String requestWrapper() {
        return this == BILDIRIM_KAYDET
                ? "BaseRequestMessageOf_ListOf_BildirimKayitIstek"
                : "BaseRequestMessageOf_" + requestType;
    }
    public boolean phase2Allowed() { return classification != HksOperationClassification.WRITE; }
    /** Output element identities from the repository's pinned WSDLs, not live certification. */
    public String responseWrapper() {
        return this == BILDIRIM_KAYDET ? "BaseResponseMessageOf_ListOf_BildirimKayitCevap"
                : "BaseResponseMessageOf_" + requestType.replace("Istek", "Cevap");
    }

    public static Optional<HksOperation> byOperationName(String operationName) {
        return Arrays.stream(values()).filter(value -> value.operationName.equals(operationName)).findFirst();
    }

    public static Optional<HksOperation> byDataset(String dataset) {
        return Arrays.stream(values()).filter(value -> value.dataset != null && value.dataset.equals(dataset)).findFirst();
    }
}
