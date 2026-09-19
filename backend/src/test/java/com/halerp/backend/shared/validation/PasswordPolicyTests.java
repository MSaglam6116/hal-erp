package com.halerp.backend.shared.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTests {

    @ParameterizedTest
    @ValueSource(strings = {"Ornek!Parola2026", "kirmizi-elma-57", "Sebze&Meyve2026", "çilekli pasta 42", "P51TestPassword1"})
    void acceptsReasonablePasswords(String password) { assertNull(PasswordPolicy.violation(password, "testadmin")); }

    @ParameterizedTest
    @ValueSource(strings = {"short1", "abcdefghijk", "1234567890123", "Password123", "qwerty1234", "aaaaaaaaaa1",
            "abcdefghij", "1234567890", "halerp1234", "sifre1234"})
    void rejectsWeakPasswords(String password) { assertNotNull(PasswordPolicy.violation(password, null), password); }

    @Test
    void enforcesLengthBounds() {
        assertNotNull(PasswordPolicy.violation("a1".repeat(4), null));
        assertNull(PasswordPolicy.violation("kirmizi-elma-57", null));
        assertNotNull(PasswordPolicy.violation("kirmizi-elma-57".repeat(5), null));
        assertNotNull(PasswordPolicy.violation(null, null));
    }

    @Test
    void multiByteCharactersRespectBcryptLimit() {
        assertNotNull(PasswordPolicy.violation("ş1".repeat(30), null));
    }

    @Test
    void rejectsPasswordContainingTheUsername() {
        assertNotNull(PasswordPolicy.violation("testadmin-2026!", "testadmin"));
        assertNull(PasswordPolicy.violation("testadmin-2026!", "ali"));
    }

    @Test
    void rejectsControlCharactersAndSurroundingWhitespace() {
        assertNotNull(PasswordPolicy.violation("kirmizi-elma-57 ", null));
        assertNotNull(PasswordPolicy.violation("kirmizi" + (char) 0 + "elma57", null));
    }
}
