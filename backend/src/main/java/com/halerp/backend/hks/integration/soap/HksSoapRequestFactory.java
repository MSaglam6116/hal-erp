package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.integration.contract.HksOperation;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

final class HksSoapRequestFactory {
    private static final String ARRAY_NAMESPACE = "http://schemas.microsoft.com/2003/10/Serialization/Arrays";

    HksSoapRequest create(HksOperation operation, Map<String, String> criteria) {
        Map<String, String> safe = criteria == null ? Map.of() : criteria;
        List<HksSoapElement> fields = switch (operation) {
            case BILDIRIM_BELGE_TIPLERI, BILDIRIM_TURLERI, SIFAT_LISTESI,
                    ILLER, ULKELER, ISLETME_TURLERI, MALIN_NITELIGI, URETIM_SEKILLERI,
                    URUN_BIRIMLERI, URUN_MIKTAR_BIRIMLERI, URUNLER -> noFields(safe);
            case ILCELER -> ordered(safe, integer("IlId"));
            case BELDELER -> ordered(safe, integer("IlceId"));
            case URUN_CINSLERI -> ordered(safe, integer("UrunId"));
            case HAL_ICI_ISYERI, DEPOLAR, SUBELER -> ordered(safe, text("TcKimlikVergiNo"));
            case BILDIRIM_ETIKET -> ordered(safe, text("AracPlakaNo"), text("BelgeNo"), dateTime("BildirimTarihi"),
                    integer("GidecekYerBeldeId"), integer("GidecekYerIlId"), integer("GidecekYerIlceId"),
                    text("MalinSahibiTcKimlikNo"));
            case BILDIRIMCININ_YAPTIGI, BILDIRIMCIYE_YAPILAN -> ordered(safe,
                    dateTime("BaslangicTarihi"), dateTime("BitisTarihi"), bool("KalanMiktariSifirdanBuyukOlanlar"),
                    longIdentity("KunyeNo"), integer("KunyeTuru"), integer("Sifat"), text("UniqueId"));
            case REFERANS_KUNYELER -> ordered(safe,
                    dateTime("BaslangicTarihi"), dateTime("BitisTarihi"), bool("KalanMiktariSifirdanBuyukOlanlar"),
                    integer("KisiSifat"), longIdentity("KunyeNo"), text("MalinSahibiTcKimlikVergiNo"), integer("UrunId"));
            case TOPLU_KUNYE -> ordered(safe, text("AracPlakaNo"), text("BelgeNo"), dateTime("BildirimTarihi"));
            case KAYITLI_KISI -> registeredPeople(safe);
            case BILDIRIM_KAYDET -> throw new com.halerp.backend.hks.integration.contract.HksOperationBlockedException();
        };
        return new HksSoapRequest(operation, fields);
    }

    private static List<HksSoapElement> noFields(Map<String, String> criteria) {
        if (!criteria.isEmpty()) throw new IllegalArgumentException("This HKS operation accepts no request criteria");
        return List.of();
    }

    private static List<HksSoapElement> registeredPeople(Map<String, String> criteria) {
        requireOnly(criteria, Set.of("TcKimlikVergiNolar"));
        String source = criteria.get("TcKimlikVergiNolar");
        if (source == null || source.isBlank()) throw new IllegalArgumentException("At least one person identifier is required");
        List<HksSoapElement> values = Arrays.stream(source.split(","))
                .map(String::trim).filter(value -> !value.isEmpty()).distinct()
                .map(value -> HksSoapElement.value(ARRAY_NAMESPACE, "string", value)).toList();
        if (values.isEmpty()) throw new IllegalArgumentException("At least one person identifier is required");
        if (values.size() > 100) throw new IllegalArgumentException("Too many person identifiers");
        return List.of(HksSoapElement.container(null, "TcKimlikVergiNolar", values));
    }

    private static List<HksSoapElement> ordered(Map<String, String> criteria, Field... definitions) {
        Set<String> allowed = new LinkedHashSet<>();
        for (Field field : definitions) allowed.add(field.name());
        requireOnly(criteria, allowed);
        List<HksSoapElement> result = new ArrayList<>();
        for (Field field : definitions) {
            String value = criteria.get(field.name());
            if (value != null) {
                field.validate(value);
                result.add(HksSoapElement.value(null, field.name(), value));
            }
        }
        return List.copyOf(result);
    }

    private static void requireOnly(Map<String, String> criteria, Set<String> allowed) {
        for (String key : criteria.keySet()) {
            if (!allowed.contains(key)) throw new IllegalArgumentException("Unsupported HKS query criterion: " + key);
        }
    }

    private record Field(String name, java.util.function.Consumer<String> validator) {
        void validate(String value) {
            if (value == null) throw new IllegalArgumentException("Null HKS criteria must be omitted");
            validator.accept(value);
        }
    }
    private static Field text(String name) { return new Field(name, value -> {}); }
    private static Field integer(String name) { return new Field(name, value -> parseInteger(name, value)); }
    private static Field longIdentity(String name) { return new Field(name, value -> parseLong(name, value)); }
    private static Field bool(String name) { return new Field(name, value -> {
        if (!"true".equals(value) && !"false".equals(value)) throw new IllegalArgumentException(name + " must be true or false");
    }); }
    private static Field dateTime(String name) { return new Field(name, value -> {
        try {
            if (value.endsWith("Z") || value.matches(".*[+-]\\d{2}:\\d{2}$")) OffsetDateTime.parse(value);
            else LocalDateTime.parse(value);
        } catch (DateTimeParseException exception) { throw new IllegalArgumentException(name + " must be an ISO date-time"); }
    }); }
    private static void parseInteger(String name, String value) {
        try { Integer.parseInt(value); }
        catch (NumberFormatException exception) { throw new IllegalArgumentException(name + " must be an integer"); }
    }
    private static void parseLong(String name, String value) {
        try { Long.parseLong(value); }
        catch (NumberFormatException exception) { throw new IllegalArgumentException(name + " must use the HKS long identifier lexical form"); }
    }
}
