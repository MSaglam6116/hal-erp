package com.halerp.backend.shared.validation;

import com.halerp.backend.customer.api.dto.CreateCustomerRequest;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.financial.api.dto.CreateCustomerCollectionRequest;
import com.halerp.backend.financial.domain.PaymentMethod;
import com.halerp.backend.sale.api.dto.CreateSaleItemRequest;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** The same DTO rules apply whichever page or import path submits the data. */
class RequestValidationTests {
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static CreateCustomerRequest customer(String name, String nationalId, String taxNumber, String phone,
                                                  String email, String address) {
        return new CreateCustomerRequest(CustomerType.INDIVIDUAL, name, nationalId, taxNumber, "Kadıköy", phone,
                email, "İstanbul", "Kadıköy", address);
    }

    private static Set<String> invalidFields(Object request) {
        return VALIDATOR.validate(request).stream().map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void acceptsRealisticTurkishCustomer() {
        var request = customer("Çiğdem Öztürk Şahin", "10000000146", "1234567890", "0532 123 45 67",
                "ciğdem@example.com.tr", "Atatürk Cad. No:5/3 Kat:2, Çankaya/Ankara");
        assertTrue(VALIDATOR.validate(request).isEmpty());
    }

    @Test
    void rejectsInvalidContactAndIdentifierFieldsWithFriendlyMessages() {
        var request = customer("Ali", "12345678901", "1234567891", "abc<script>", "test@gmail", "x");
        var violations = VALIDATOR.validate(request);
        assertEquals(Set.of("nationalId", "taxNumber", "phone", "email"),
                violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet()));
        assertTrue(violations.stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet()).containsAll(
                Set.of("Lütfen geçerli bir e-posta adresi girin.", "Lütfen geçerli bir telefon numarası girin.",
                        "Lütfen geçerli bir T.C. Kimlik No girin.", "Lütfen geçerli bir vergi numarası girin.")));
    }

    @Test
    void blankOptionalFieldsAreAllowedButRequiredNameIsNot() {
        assertTrue(VALIDATOR.validate(customer("Ali", null, null, "  ", "", null)).isEmpty());
        assertEquals(Set.of("name"), invalidFields(customer("   ", null, null, null, null, null)));
        assertEquals(Set.of("name"), invalidFields(customer(null, null, null, null, null, null)));
    }

    @Test
    void rejectsControlCharactersMarkupAndOverlongText() {
        assertEquals(Set.of("name"), invalidFields(customer("Ali" + (char) 0 + "x", null, null, null, null, null)));
        assertEquals(Set.of("name"), invalidFields(customer("<script>alert(1)</script>", null, null, null, null, null)));
        assertEquals(Set.of("address"), invalidFields(customer("Ali", null, null, null, null, "a".repeat(501))));
        assertEquals(Set.of("name"), invalidFields(customer("a".repeat(201), null, null, null, null, null)));
        assertTrue(VALIDATOR.validate(customer("' OR '1'='1", null, null, null, null, "../../etc/passwd")).isEmpty());
    }

    @Test
    void quantityAndPriceBoundaries() {
        UUID product = UUID.randomUUID();
        assertTrue(VALIDATOR.validate(sale(product, "0.001", "0")).isEmpty());
        assertTrue(VALIDATOR.validate(sale(product, "1000000", "1000000")).isEmpty());
        assertEquals(Set.of("quantity"), invalidFields(sale(product, "0", "10")));
        assertEquals(Set.of("quantity"), invalidFields(sale(product, "-999999999", "10")));
        assertEquals(Set.of("quantity"), invalidFields(sale(product, "1000000.001", "10")));
        assertEquals(Set.of("quantity"), invalidFields(sale(product, "999999999999999999999", "10")));
        assertEquals(Set.of("quantity"), invalidFields(sale(product, "1.0001", "10")));
        assertEquals(Set.of("unitPrice"), invalidFields(sale(product, "1", "-0.01")));
        assertEquals(Set.of("unitPrice"), invalidFields(sale(product, "1", "1000000.01")));
    }

    @Test
    void paymentAmountBoundaries() {
        assertTrue(VALIDATOR.validate(collection("0.01")).isEmpty());
        assertTrue(VALIDATOR.validate(collection("1000000000")).isEmpty());
        assertEquals(Set.of("amount"), invalidFields(collection("0")));
        assertEquals(Set.of("amount"), invalidFields(collection("-5")));
        assertEquals(Set.of("amount"), invalidFields(collection("1000000000.01")));
        assertEquals(Set.of("amount"), invalidFields(collection("10.123")));
    }

    private static CreateSaleItemRequest sale(UUID product, String quantity, String price) {
        return new CreateSaleItemRequest(product, new BigDecimal(quantity), UnitOfMeasure.KG, new BigDecimal(price),
                null);
    }

    private static CreateCustomerCollectionRequest collection(String amount) {
        return new CreateCustomerCollectionRequest(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal(amount),
                LocalDate.now(), PaymentMethod.CASH, null, null);
    }
}
