package com.halerp.backend.shared.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class InputRulesTests {

    @ParameterizedTest
    @ValueSource(strings = {"ali@example.com", " ali@example.com ", "ali.veli+hal@sub.example.com.tr",
            "şükrü@örnek.com", "a@b.co", "o'neil@example.com"})
    void acceptsRealEmails(String value) { assertTrue(InputRules.isValidEmail(value), value); }

    @ParameterizedTest
    @ValueSource(strings = {"test", "test@", "@gmail.com", "test@gmail", "test..test@gmail.com", ".a@b.com",
            "a.@b.com", "a b@c.com", "a@@b.com", "a@b..com", "a@-b.com", "a@b-.com", "a@b.c", "a@1.2",
            "<script>@x.com", "a@b.com<x>"})
    void rejectsMalformedEmails(String value) { assertFalse(InputRules.isValidEmail(value), value); }

    @Test
    void emailLengthIsBounded() {
        assertFalse(InputRules.isValidEmail("a".repeat(65) + "@example.com"));
        assertFalse(InputRules.isValidEmail("a@" + "b".repeat(64) + ".com"));
        assertFalse(InputRules.isValidEmail("a@" + "b.".repeat(80) + "com"));
    }

    @Test
    void emailNormalizationTrimsAndLowercases() {
        assertEquals("ali@example.com", InputRules.normalizeEmail("  ALI@Example.COM "));
        assertNull(InputRules.normalizeEmail("   "));
        assertNull(InputRules.normalizeEmail(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"+905321234567", "05321234567", "5321234567", "905321234567", "+90 532 123 45 67",
            "0 (532) 123-45-67", "0212 555 12 34", "00905321234567"})
    void normalizesTurkishPhones(String value) {
        String normalized = InputRules.normalizePhone(value);
        assertNotNull(normalized, value);
        assertTrue(normalized.startsWith("+90") && normalized.length() == 13, normalized);
    }

    @Test
    void phoneNormalizedForm() {
        assertEquals("+905321234567", InputRules.normalizePhone("0532 123 45 67"));
        assertEquals("+902125551234", InputRules.normalizePhone("(0212) 555-12-34"));
        assertEquals("+4915112345678", InputRules.normalizePhone("+49 151 12345678"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "abc<script>", "0532abc4567", "+90532123456", "053212345678", "0132 123 45 67",
            "+0532123456", "1234", "+1234", "+9999999999999999", "532-123-45-6x", "+90 1 532 123 45 67"})
    void rejectsInvalidPhones(String value) { assertNull(InputRules.normalizePhone(value), value); }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void blankPhoneIsNotAPhone(String value) { assertNull(InputRules.normalizePhone(value)); }

    @Test
    void validatesTcKnChecksum() {
        assertTrue(InputRules.isValidTcKn("10000000146"));
        assertFalse(InputRules.isValidTcKn("12345678901"));
        assertFalse(InputRules.isValidTcKn("10000000147"));
        assertFalse(InputRules.isValidTcKn("00000000000"));
        assertFalse(InputRules.isValidTcKn("1000000014"));
        assertFalse(InputRules.isValidTcKn("1000000014a"));
        assertFalse(InputRules.isValidTcKn(null));
    }

    @Test
    void validatesVknChecksum() {
        assertTrue(InputRules.isValidVkn("1234567890"));
        assertTrue(InputRules.isValidVkn("9876543217"));
        assertFalse(InputRules.isValidVkn("1234567891"));
        assertFalse(InputRules.isValidVkn("123456789"));
        assertFalse(InputRules.isValidVkn("12345678901"));
        assertFalse(InputRules.isValidVkn("12345abcde"));
    }

    @Test
    void taxNumberAcceptsVknOrTcKn() {
        assertTrue(InputRules.isValidTaxNumber("1234567890"));
        assertTrue(InputRules.isValidTaxNumber("10000000146"));
        assertFalse(InputRules.isValidTaxNumber("1234567891"));
        assertFalse(InputRules.isValidTaxNumber("12345678901"));
    }

    @Test
    void masksIdentifiers() {
        assertEquals("********146", InputRules.maskIdentifier("10000000146"));
        assertEquals("12", InputRules.maskIdentifier("12"));
        assertNull(InputRules.maskIdentifier(null));
    }

    @Test
    void safeTextAllowsTurkishUnicodeAndPunctuation() {
        assertTrue(InputRules.isSafeText("Çiğdem Öztürk Şahin & Ortakları Ltd. Şti. (İstanbul) 5 < 10"));
        assertTrue(InputRules.isSafeText("Atatürk Cad. No:5/3 Kat:2, Çankaya/Ankara\nİkinci satır"));
        assertTrue(InputRules.isSafeText(null));
    }

    @Test
    void safeTextRejectsControlCharactersAndMarkup() {
        assertFalse(InputRules.isSafeText("Ali" + (char) 0 + "Veli"));
        assertFalse(InputRules.isSafeText("Ali" + (char) 7));
        assertFalse(InputRules.isSafeText("a\u200Bb"));
        assertFalse(InputRules.isSafeText("<script>alert(1)</script>"));
        assertFalse(InputRules.isSafeText("x </div>"));
        assertFalse(InputRules.isSafeText("<!-- x -->"));
    }

    @Test
    void pathTraversalAndSqlLikeInputAreOrdinaryTextForValidation() {
        // Injection is prevented by parameterised queries and output encoding, not by stripping characters.
        assertTrue(InputRules.isSafeText("' OR '1'='1"));
        assertTrue(InputRules.isSafeText("../../etc/passwd"));
    }
}
