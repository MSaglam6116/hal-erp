package com.halerp.backend.hks.domain;

import java.math.BigDecimal;

/**
 * HAL-owned, provider-neutral representation of exactly one BildirimKayitIstek.
 * Nullable fields preserve the WSDL's minOccurs=0 contract; IDs remain external strings.
 */
public record HksNotificationPayload(
        Goods goods,
        String notificationTypeId,
        Notifier notifier,
        SecondPerson secondPerson,
        Destination destination,
        String referenceKunyeNumber,
        String uniqueId) {

    public HksNotificationPayload {
        notificationTypeId = integerIdentity(notificationTypeId, "BildirimTuru");
        referenceKunyeNumber = longIdentity(referenceKunyeNumber, "ReferansBildirimKunyeNo");
        uniqueId = clean(uniqueId);
        if (goods == null) throw new IllegalArgumentException("HKS goods information is required by HAL approval policy");
        if (notificationTypeId == null) throw new IllegalArgumentException("HKS notification type is required by HAL approval policy");
    }

    public record Goods(
            Boolean sendToAnalysis,
            String originCountryId,
            String productVarietyId,
            String productId,
            BigDecimal quantity,
            String qualificationId,
            BigDecimal salePrice,
            String quantityUnitId,
            String productionTownId,
            String productionProvinceId,
            String productionDistrictId,
            String productionMethodId) {
        public Goods {
            originCountryId = integerIdentity(originCountryId, "GelenUlkeId");
            productVarietyId = integerIdentity(productVarietyId, "MalinCinsiId");
            productId = integerIdentity(productId, "MalinKodNo");
            qualificationId = integerIdentity(qualificationId, "MalinNiteligi");
            quantityUnitId = integerIdentity(quantityUnitId, "MiktarBirimId");
            productionTownId = integerIdentity(productionTownId, "UretimBeldeId");
            productionProvinceId = integerIdentity(productionProvinceId, "UretimIlId");
            productionDistrictId = integerIdentity(productionDistrictId, "UretimIlceId");
            productionMethodId = integerIdentity(productionMethodId, "UretimSekli");
            if (productId == null || quantityUnitId == null || quantity == null || quantity.signum() <= 0) {
                throw new IllegalArgumentException("HKS product, positive quantity and quantity unit are required by HAL approval policy");
            }
            if (salePrice != null && salePrice.signum() < 0) throw new IllegalArgumentException("HKS sale price cannot be negative");
        }
        @Override public String toString() { return "Goods[REDACTED]"; }
    }

    public record Notifier(String personRoleId) {
        public Notifier { personRoleId = integerIdentity(personRoleId, "Bildirimci.KisiSifat"); }
        @Override public String toString() { return "Notifier[REDACTED]"; }
    }

    public record SecondPerson(String name, String mobilePhone, String birthDate,
                               String email, String personRoleId,
                               String identityOrTaxNumber, Boolean foreignPerson) {
        public SecondPerson {
            name = clean(name); mobilePhone = clean(mobilePhone); birthDate = clean(birthDate);
            email = clean(email); identityOrTaxNumber = clean(identityOrTaxNumber);
            personRoleId = integerIdentity(personRoleId, "IkinciKisi.KisiSifat");
        }
        @Override public String toString() { return "SecondPerson[REDACTED]"; }
    }

    public record Destination(String vehiclePlate, String documentNumber, String documentTypeId,
                              String workplaceId, String countryId, String townId,
                              String provinceId, String districtId, String businessTypeId) {
        public Destination {
            vehiclePlate = clean(vehiclePlate); documentNumber = clean(documentNumber);
            documentTypeId = integerIdentity(documentTypeId, "BelgeTipi");
            workplaceId = integerIdentity(workplaceId, "GidecekIsyeriId");
            countryId = integerIdentity(countryId, "GidecekUlkeId");
            townId = integerIdentity(townId, "GidecekYerBeldeId");
            provinceId = integerIdentity(provinceId, "GidecekYerIlId");
            districtId = integerIdentity(districtId, "GidecekYerIlceId");
            businessTypeId = integerIdentity(businessTypeId, "GidecekYerIsletmeTuruId");
        }
        @Override public String toString() { return "Destination[REDACTED]"; }
    }

    private static String integerIdentity(String value, String field) {
        String clean = clean(value);
        if (clean == null) return null;
        try { Integer.parseInt(clean); return clean; }
        catch (NumberFormatException exception) { throw new IllegalArgumentException(field + " must use the HKS int lexical form"); }
    }
    private static String longIdentity(String value, String field) {
        String clean = clean(value);
        if (clean == null) return null;
        try { Long.parseLong(clean); return clean; }
        catch (NumberFormatException exception) { throw new IllegalArgumentException(field + " must use the HKS long lexical form"); }
    }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    @Override public String toString() { return "HksNotificationPayload[REDACTED]"; }
}
