package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.domain.HksNotificationPayload;
import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.contract.HksService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class HksBildirimKaydetRequestMapper {
    private static final String CONTRACT = HksService.BILDIRIM.contractNamespace();
    private static final String MODEL = HksSoapEnvelopeWriter.BILDIRIM_MODEL_NAMESPACE;

    public HksSoapRequest map(List<HksNotificationPayload> items) {
        if (items == null || items.size() != 1 || items.getFirst() == null) {
            throw new IllegalArgumentException("BildirimKaydet requires exactly one non-null item");
        }
        return new HksSoapRequest(HksOperation.BILDIRIM_KAYDET,
                List.of(HksSoapElement.container(CONTRACT, "BildirimKayitIstek", root(items.getFirst()))));
    }

    private static List<HksSoapElement> root(HksNotificationPayload payload) {
        List<HksSoapElement> fields = new ArrayList<>();
        fields.add(HksSoapElement.container(CONTRACT, "BildirimMalBilgileri", goods(payload.goods())));
        add(fields, CONTRACT, "BildirimTuru", payload.notificationTypeId());
        if (payload.notifier() != null) fields.add(HksSoapElement.container(CONTRACT, "BildirimciBilgileri", notifier(payload.notifier())));
        if (payload.secondPerson() != null) fields.add(HksSoapElement.container(CONTRACT, "IkinciKisiBilgileri", second(payload.secondPerson())));
        if (payload.destination() != null) fields.add(HksSoapElement.container(CONTRACT, "MalinGidecekYerBilgileri", destination(payload.destination())));
        add(fields, CONTRACT, "ReferansBildirimKunyeNo", payload.referenceKunyeNumber());
        add(fields, CONTRACT, "UniqueId", payload.uniqueId());
        return fields;
    }

    private static List<HksSoapElement> goods(HksNotificationPayload.Goods goods) {
        List<HksSoapElement> fields = new ArrayList<>();
        add(fields, MODEL, "AnalizeGonderilecekMi", lexical(goods.sendToAnalysis()));
        add(fields, MODEL, "GelenUlkeId", goods.originCountryId());
        add(fields, MODEL, "MalinCinsiId", goods.productVarietyId());
        add(fields, MODEL, "MalinKodNo", goods.productId());
        add(fields, MODEL, "MalinMiktari", lexical(goods.quantity()));
        add(fields, MODEL, "MalinNiteligi", goods.qualificationId());
        add(fields, MODEL, "MalinSatisFiyat", lexical(goods.salePrice()));
        add(fields, MODEL, "MiktarBirimId", goods.quantityUnitId());
        add(fields, MODEL, "UretimBeldeId", goods.productionTownId());
        add(fields, MODEL, "UretimIlId", goods.productionProvinceId());
        add(fields, MODEL, "UretimIlceId", goods.productionDistrictId());
        add(fields, MODEL, "UretimSekli", goods.productionMethodId());
        return fields;
    }

    private static List<HksSoapElement> notifier(HksNotificationPayload.Notifier value) {
        List<HksSoapElement> fields = new ArrayList<>();
        add(fields, MODEL, "KisiSifat", value.personRoleId());
        return fields;
    }

    private static List<HksSoapElement> second(HksNotificationPayload.SecondPerson value) {
        List<HksSoapElement> fields = new ArrayList<>();
        add(fields, MODEL, "AdSoyad", value.name());
        add(fields, MODEL, "CepTel", value.mobilePhone());
        add(fields, MODEL, "DogumTarihi", value.birthDate());
        add(fields, MODEL, "Eposta", value.email());
        add(fields, MODEL, "KisiSifat", value.personRoleId());
        add(fields, MODEL, "TcKimlikVergiNo", value.identityOrTaxNumber());
        add(fields, MODEL, "YurtDisiMi", lexical(value.foreignPerson()));
        return fields;
    }

    private static List<HksSoapElement> destination(HksNotificationPayload.Destination value) {
        List<HksSoapElement> fields = new ArrayList<>();
        add(fields, MODEL, "AracPlakaNo", value.vehiclePlate());
        add(fields, MODEL, "BelgeNo", value.documentNumber());
        add(fields, MODEL, "BelgeTipi", value.documentTypeId());
        add(fields, MODEL, "GidecekIsyeriId", value.workplaceId());
        add(fields, MODEL, "GidecekUlkeId", value.countryId());
        add(fields, MODEL, "GidecekYerBeldeId", value.townId());
        add(fields, MODEL, "GidecekYerIlId", value.provinceId());
        add(fields, MODEL, "GidecekYerIlceId", value.districtId());
        add(fields, MODEL, "GidecekYerIsletmeTuruId", value.businessTypeId());
        return fields;
    }

    private static void add(List<HksSoapElement> fields, String namespace, String name, String value) {
        if (value != null) fields.add(HksSoapElement.value(namespace, name, value));
    }
    private static String lexical(Boolean value) { return value == null ? null : value.toString(); }
    private static String lexical(BigDecimal value) { return value == null ? null : value.toPlainString(); }
}
