package com.halerp.backend.einvoice.application;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Turns a monetary amount into its Turkish-written form, e.g. "OnikiBinTürkLirasıSıfırKuruş",
 * the "Yalnız" line expected on a GIB-style invoice next to the payable total.
 * Pure value-only helper; no locale lookups, no reflection.
 */
final class TurkishMoneyWords {
    private static final String[] ONES = {"", "Bir", "İki", "Üç", "Dört", "Beş", "Altı", "Yedi", "Sekiz", "Dokuz"};
    private static final String[] TENS = {"", "On", "Yirmi", "Otuz", "Kırk", "Elli", "Altmış", "Yetmiş", "Seksen", "Doksan"};

    private TurkishMoneyWords() {}

    static String toWords(BigDecimal amount) {
        if (amount == null) return "";
        BigDecimal rounded = amount.setScale(2, RoundingMode.HALF_UP);
        long lira = rounded.longValue();
        int kurus = rounded.subtract(BigDecimal.valueOf(lira)).movePointRight(2).abs().intValue();
        return readGroup(lira) + "TürkLirası" + readTwoDigit(kurus) + "Kuruş";
    }

    private static String readGroup(long value) {
        if (value == 0) return "Sıfır";
        if (value < 0) return "Eksi" + readGroup(-value);
        StringBuilder out = new StringBuilder();
        long milyar = value / 1_000_000_000L;
        if (milyar > 0) { out.append(readGroup(milyar)).append("Milyar"); value %= 1_000_000_000L; }
        long milyon = value / 1_000_000L;
        if (milyon > 0) { out.append(readGroup(milyon)).append("Milyon"); value %= 1_000_000L; }
        long bin = value / 1_000L;
        if (bin > 0) {
            if (bin == 1) out.append("Bin"); else out.append(readGroup(bin)).append("Bin");
            value %= 1_000L;
        }
        if (value > 0) out.append(readThreeDigit((int) value));
        return out.toString();
    }

    private static String readThreeDigit(int value) {
        StringBuilder out = new StringBuilder();
        int hundreds = value / 100;
        if (hundreds > 0) {
            if (hundreds == 1) out.append("Yüz"); else out.append(ONES[hundreds]).append("Yüz");
        }
        out.append(readTwoDigit(value % 100));
        return out.toString();
    }

    private static String readTwoDigit(int value) {
        StringBuilder out = new StringBuilder();
        int tens = value / 10;
        int ones = value % 10;
        if (tens > 0) out.append(TENS[tens]);
        if (ones > 0) out.append(ONES[ones]);
        return out.toString();
    }
}
