package com.halerp.backend.shared.validation;

import java.util.Locale;

/**
 * Central, regex-free input rules shared by every request DTO, import validator and service.
 * Hand-written scanners keep the rules readable and immune to catastrophic backtracking.
 */
public final class InputRules {
    public static final int EMAIL_MAX_LENGTH = 150;
    private static final int EMAIL_LOCAL_MAX = 64;
    private static final int DOMAIN_LABEL_MAX = 63;
    private static final String EMAIL_LOCAL_SYMBOLS = "!#$%&'*+/=?^_`{|}~-";

    private InputRules() {}

    // ---- Text -----------------------------------------------------------------------------

    /** True when the value contains control characters other than ordinary line breaks / tabs. */
    public static boolean hasControlCharacters(String value) {
        if (value == null) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t') continue;
            if (Character.isISOControl(c) || c == '\u200B' || c == '\u202E' || c == '\uFEFF') return true;
        }
        return false;
    }

    /** True for markup-looking content such as {@code <script>} or {@code </div>}; a bare "<" or "a < b" is fine. */
    public static boolean containsHtmlTag(String value) {
        if (value == null) return false;
        for (int i = 0; i + 1 < value.length(); i++) {
            if (value.charAt(i) != '<') continue;
            char next = value.charAt(i + 1);
            if (Character.isLetter(next) || next == '/' || next == '!' || next == '?') return true;
        }
        return false;
    }

    public static boolean isSafeText(String value) {
        return value == null || (!hasControlCharacters(value) && !containsHtmlTag(value));
    }

    // ---- E-mail ---------------------------------------------------------------------------

    /** Practical RFC 5321/5322 subset: no quoted strings or comments, international letters allowed. */
    public static boolean isValidEmail(String value) {
        if (value == null) return false;
        String email = value.trim();
        if (email.isEmpty() || email.length() > EMAIL_MAX_LENGTH) return false;
        int at = email.indexOf('@');
        if (at <= 0 || at != email.lastIndexOf('@') || at == email.length() - 1) return false;
        return isValidLocalPart(email.substring(0, at)) && isValidDomain(email.substring(at + 1));
    }

    public static String normalizeEmail(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isValidLocalPart(String local) {
        if (local.length() > EMAIL_LOCAL_MAX || local.charAt(0) == '.' || local.charAt(local.length() - 1) == '.') {
            return false;
        }
        char previous = 0;
        for (int i = 0; i < local.length(); i++) {
            char c = local.charAt(i);
            if (c == '.' && previous == '.') return false;
            if (!(Character.isLetterOrDigit(c) || c == '.' || EMAIL_LOCAL_SYMBOLS.indexOf(c) >= 0)) return false;
            previous = c;
        }
        return true;
    }

    private static boolean isValidDomain(String domain) {
        if (domain.length() > 253 || domain.indexOf('.') < 0) return false;
        String[] labels = domain.split("\\.", -1);
        for (String label : labels) {
            if (label.isEmpty() || label.length() > DOMAIN_LABEL_MAX
                    || label.charAt(0) == '-' || label.charAt(label.length() - 1) == '-') return false;
            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);
                if (!(Character.isLetterOrDigit(c) || c == '-')) return false;
            }
        }
        String tld = labels[labels.length - 1];
        return tld.length() >= 2 && !tld.chars().allMatch(Character::isDigit);
    }

    // ---- Phone ----------------------------------------------------------------------------

    /**
     * Returns the E.164 form ({@code +905321234567}) or {@code null} when the value is not a plausible number.
     * Accepts 0532…, 532…, 90532…, +90 532…, with spaces, dashes, dots and parentheses. Non-Turkish numbers are
     * accepted only in explicit {@code +<country code>} form.
     */
    public static String normalizePhone(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return null;
        boolean plus = trimmed.startsWith("+");
        StringBuilder digits = new StringBuilder();
        for (int i = plus ? 1 : 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c >= '0' && c <= '9') digits.append(c);
            else if (c == ' ' || c == '-' || c == '.' || c == '(' || c == ')') continue;
            else return null;
        }
        String d = digits.toString();
        if (plus) {
            if (d.startsWith("90")) return isTurkishNational(d.substring(2)) ? "+" + d : null;
            return d.length() >= 8 && d.length() <= 15 && d.charAt(0) != '0' ? "+" + d : null;
        }
        if (d.startsWith("0090")) d = d.substring(4);
        else if (d.startsWith("90") && d.length() == 12) d = d.substring(2);
        else if (d.startsWith("0") && d.length() == 11) d = d.substring(1);
        return isTurkishNational(d) ? "+90" + d : null;
    }

    public static boolean isValidPhone(String value) { return normalizePhone(value) != null; }

    private static boolean isTurkishNational(String national) {
        if (national.length() != 10) return false;
        char first = national.charAt(0);
        return first == '2' || first == '3' || first == '4' || first == '5' || first == '8';
    }

    // ---- Turkish identity / tax numbers ---------------------------------------------------

    /** T.C. Kimlik No: 11 digits, first digit non-zero, 10th and 11th digits are checksums. */
    public static boolean isValidTcKn(String value) {
        if (value == null || value.length() != 11 || !allDigits(value) || value.charAt(0) == '0') return false;
        int[] d = digits(value);
        int odd = d[0] + d[2] + d[4] + d[6] + d[8];
        int even = d[1] + d[3] + d[5] + d[7];
        if (Math.floorMod(odd * 7 - even, 10) != d[9]) return false;
        int sum = 0;
        for (int i = 0; i < 10; i++) sum += d[i];
        return sum % 10 == d[10];
    }

    /** Vergi Kimlik No: 10 digits with the GİB checksum algorithm. */
    public static boolean isValidVkn(String value) {
        if (value == null || value.length() != 10 || !allDigits(value)) return false;
        int[] d = digits(value);
        int sum = 0;
        for (int i = 0; i < 9; i++) {
            int tmp = (d[i] + (9 - i)) % 10;
            int v = (tmp * (1 << (9 - i))) % 9;
            if (tmp != 0 && v == 0) v = 9;
            sum += v;
        }
        return (10 - sum % 10) % 10 == d[9];
    }

    /** A tax number is a VKN (companies) or a T.C. Kimlik No (sole proprietors). */
    public static boolean isValidTaxNumber(String value) { return isValidVkn(value) || isValidTcKn(value); }

    /** Masks all but the last three digits for display and logging, e.g. {@code ********146}. */
    public static String maskIdentifier(String value) {
        if (value == null || value.length() <= 3) return value;
        return "*".repeat(value.length() - 3) + value.substring(value.length() - 3);
    }

    private static boolean allDigits(String value) {
        for (int i = 0; i < value.length(); i++) if (value.charAt(i) < '0' || value.charAt(i) > '9') return false;
        return true;
    }

    private static int[] digits(String value) {
        int[] result = new int[value.length()];
        for (int i = 0; i < result.length; i++) result[i] = value.charAt(i) - '0';
        return result;
    }
}
