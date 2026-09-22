package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.integration.contract.HksOperation;

import java.util.Map;
import java.util.Set;

final class HksResponseSchema {
    private static final Set<String> BILDIRIM_FIELDS = Set.of(
            "AnalizStatus", "AracPlakaNo", "BelgeNo", "BelgeTipi", "BildirimTarihi", "BildirimTuru",
            "BildirimciTcKimlikVergiNo", "GidecekIsyeriId", "GidecekYerTuruId", "KalanMiktar", "KunyeNo",
            "MalinAdi", "MalinCinsKodNo", "MalinCinsi", "MalinKodNo", "MalinMiktari",
            "MalinSahibiTcKimlikVergiNo", "MalinSatisFiyati", "MalinTuru", "MalinTuruKodNo",
            "MiktarBirimId", "MiktarBirimiAd", "RusumMiktari", "Sifat", "UniqueId", "UreticiTcKimlikVergiNo");
    private static final Set<String> REFERANS_FIELDS = Set.of(
            "AnalizStatus", "AracPlakaNo", "BelgeNo", "BelgeTipi", "BildirimTarihi", "BildirimTuru",
            "BildirimciTcKimlikVergiNo", "GidecekIsyeriId", "GidecekYerTuruId", "KalanMiktar", "KunyeNo",
            "MalinAdi", "MalinCinsKodNo", "MalinCinsi", "MalinKodNo", "MalinMiktari",
            "MalinSahibiTcKimlikVergiNo", "MalinTuru", "MalinTuruKodNo", "MiktarBirimId",
            "MiktarBirimiAd", "UreticiTcKimlikVergiNo");
    private static final Set<String> ETIKET_FIELDS = Set.of(
            "IsletmeAdi", "KayitTarihi", "MalinAdi", "MalinAlisFiyat", "MalinCinsAdi", "MalinKunyeNo",
            "MalinMiktar", "MiktarBirimAd", "MiktarBirimId", "UreticisininAdUnvani", "UretimSekliAdi",
            "UretimSekliId", "UretimTarihi", "UretimYeri");
    private static final Set<String> TOPLU_FIELDS = Set.of(
            "AracPlakaNo", "BelgeNo", "BelgeTipi", "BelgeTipiAdi", "Bildirimci",
            "GidecekYerIsletenTcKimlikVergiNo", "KayitTarihi", "MalinAdi", "MalinKunyeNo", "MalinMiktar",
            "MalinSahibAdi", "MalinSahibiTcVergiNo", "MiktarBirimAd", "MiktarBirimId", "Nereden", "Nereye",
            "TcKimlikVergiNo");
    private static final Set<String> DECIMALS = Set.of(
            "MalinAlisFiyat", "MalinMiktar", "MalinMiktari", "KalanMiktar", "MalinSatisFiyati", "RusumMiktari");

    private static final Map<HksOperation, Set<String>> FIELDS = Map.ofEntries(
            Map.entry(HksOperation.BILDIRIM_BELGE_TIPLERI, Set.of("BelgeTipiAdi", "Id")),
            Map.entry(HksOperation.BILDIRIM_ETIKET, ETIKET_FIELDS),
            Map.entry(HksOperation.BILDIRIM_TURLERI, Set.of("BildirimTuruAdi", "Id")),
            Map.entry(HksOperation.BILDIRIMCININ_YAPTIGI, BILDIRIM_FIELDS),
            Map.entry(HksOperation.BILDIRIMCIYE_YAPILAN, BILDIRIM_FIELDS),
            Map.entry(HksOperation.KAYITLI_KISI, Set.of("KayitliKisiMi", "Sifatlari", "TcKimlikVergiNo")),
            Map.entry(HksOperation.REFERANS_KUNYELER, REFERANS_FIELDS),
            Map.entry(HksOperation.SIFAT_LISTESI, Set.of("Id", "SifatAdi")),
            Map.entry(HksOperation.TOPLU_KUNYE, TOPLU_FIELDS),
            Map.entry(HksOperation.ILLER, Set.of("Id", "IlAdi")),
            Map.entry(HksOperation.ILCELER, Set.of("Id", "IlceAdi")),
            Map.entry(HksOperation.BELDELER, Set.of("BeldeAdi", "Id")),
            Map.entry(HksOperation.ULKELER, Set.of("Id", "UlkeAdi")),
            Map.entry(HksOperation.HAL_ICI_ISYERI, Set.of("HalAdi", "HalId", "Id", "IsyeriAdi", "TcKimlikVergiNo")),
            Map.entry(HksOperation.ISLETME_TURLERI, Set.of("Id", "IsletmeTuruAdi")),
            Map.entry(HksOperation.DEPOLAR, Set.of("Adres", "BeldeId", "DepoAdi", "Halicimi", "Id", "IlId", "IlceId")),
            Map.entry(HksOperation.SUBELER, Set.of("Adres", "BeldeId", "Id", "IlId", "IlceId", "IsyeriTuru", "SubeAdi")),
            Map.entry(HksOperation.MALIN_NITELIGI, Set.of("Id", "MalinNiteligiAdi")),
            Map.entry(HksOperation.URETIM_SEKILLERI, Set.of("Id", "UretimSekliAdi")),
            Map.entry(HksOperation.URUN_BIRIMLERI, Set.of("Id", "UrunBirimAdi")),
            Map.entry(HksOperation.URUN_CINSLERI, Set.of("Id", "Ithalmi", "UretimSekliId", "UrunCinsiAdi", "UrunId", "UrunKodu")),
            Map.entry(HksOperation.URUN_MIKTAR_BIRIMLERI, Set.of("MiktarBirimAd", "MiktarBirimId", "UrunId")),
            Map.entry(HksOperation.URUNLER, Set.of("Id", "UrunAdi"))
    );

    static Set<String> fields(HksOperation operation) { return FIELDS.getOrDefault(operation, Set.of()); }
    static boolean decimal(String field) { return DECIMALS.contains(field); }
    private HksResponseSchema() {}
}
