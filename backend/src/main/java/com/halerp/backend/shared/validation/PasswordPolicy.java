package com.halerp.backend.shared.validation;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Single password rule set for every account type. Composition rules are deliberately light (a letter plus a digit
 * or symbol) and paired with a length floor and a common-password check, following current NIST guidance.
 */
public final class PasswordPolicy {
    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 64;
    private static final int BCRYPT_MAX_BYTES = 72;

    private static final Set<String> COMMON = Set.of(
            "password", "password1", "password12", "password123", "password1234", "passw0rd", "p@ssw0rd", "p@ssword",
            "qwerty", "qwerty123", "qwertyuiop", "qwerty1234", "asdfghjkl", "zxcvbnm", "1q2w3e4r", "1qaz2wsx",
            "iloveyou", "welcome", "welcome1", "welcome123", "admin", "admin123", "admin1234", "administrator",
            "letmein", "monkey", "dragon", "football", "baseball", "abc123", "abcd1234", "abcdef123", "trustno1",
            "sifre", "sifre123", "sifre1234", "parola", "parola123", "parola1234", "halerp", "halerp123", "halerp1234",
            "istanbul", "istanbul34", "ankara06", "izmir35", "fenerbahce", "galatasaray", "besiktas", "trabzonspor",
            "changeme", "changeme1", "default", "test1234", "testtest", "test123456", "123456789", "1234567890",
            "12345678", "0123456789", "987654321", "111111111", "1234qwer", "qwer1234", "asdf1234", "zaq12wsx");

    private PasswordPolicy() {}

    /** Returns a Turkish, user-facing reason, or {@code null} when the password is acceptable. */
    public static String violation(String password, String username) {
        if (password == null || password.length() < MIN_LENGTH) {
            return "Şifre en az " + MIN_LENGTH + " karakter olmalıdır.";
        }
        if (password.length() > MAX_LENGTH || password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            return "Şifre en fazla " + MAX_LENGTH + " karakter olabilir.";
        }
        if (password.chars().anyMatch(Character::isISOControl) || !password.equals(password.strip())) {
            return "Şifre başında/sonunda boşluk veya geçersiz karakter içeremez.";
        }
        boolean letter = password.chars().anyMatch(Character::isLetter);
        boolean digitOrSymbol = password.chars().anyMatch(c -> !Character.isLetter(c));
        if (!letter || !digitOrSymbol) return "Şifre en az bir harf ile bir rakam veya sembol içermelidir.";
        String folded = password.toLowerCase(Locale.ROOT);
        if (COMMON.contains(folded) || COMMON.contains(folded.replaceAll("[^a-z0-9]", ""))) {
            return "Bu şifre çok yaygın kullanılıyor. Lütfen daha özgün bir şifre seçin.";
        }
        if (password.chars().distinct().count() <= 2 || isSequence(folded)) {
            return "Şifre tekrar eden veya ardışık karakterlerden oluşamaz.";
        }
        if (username != null && username.length() >= 3 && folded.contains(username.toLowerCase(Locale.ROOT))) {
            return "Şifre kullanıcı adınızı içeremez.";
        }
        return null;
    }

    private static boolean isSequence(String value) {
        int step = value.charAt(1) - value.charAt(0);
        if (Math.abs(step) != 1) return false;
        for (int i = 1; i < value.length(); i++) if (value.charAt(i) - value.charAt(i - 1) != step) return false;
        return true;
    }
}
