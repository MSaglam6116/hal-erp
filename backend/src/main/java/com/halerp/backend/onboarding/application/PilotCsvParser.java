package com.halerp.backend.onboarding.application;

import com.halerp.backend.onboarding.domain.ImportType;

import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;

public final class PilotCsvParser {
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    public static final int MAX_ROWS = 10_000;
    private static final Map<ImportType, Set<String>> HEADERS = Map.of(
            ImportType.CUSTOMER, Set.of("type", "name", "national_id", "tax_number", "tax_office", "phone", "email", "city", "district", "address"),
            ImportType.PRODUCER, Set.of("type", "name", "national_id", "tax_number", "tax_office", "phone", "email", "city", "district", "address"),
            ImportType.PRODUCT, Set.of("code", "name", "category", "variety", "grade", "unit"),
            ImportType.CUSTOMER_OPENING_BALANCE, Set.of("national_id", "tax_number", "amount", "reason"),
            ImportType.PRODUCER_OPENING_BALANCE, Set.of("national_id", "tax_number", "amount", "reason"),
            ImportType.OPENING_INVENTORY, Set.of("branch_code", "product_code", "quantity", "unit", "unit_cost", "reason")
    );
    private static final Map<ImportType, Set<String>> REQUIRED = Map.of(
            ImportType.CUSTOMER, Set.of("type", "name"), ImportType.PRODUCER, Set.of("type", "name"),
            ImportType.PRODUCT, Set.of("code", "name", "unit"),
            ImportType.CUSTOMER_OPENING_BALANCE, Set.of("amount", "reason"),
            ImportType.PRODUCER_OPENING_BALANCE, Set.of("amount", "reason"),
            ImportType.OPENING_INVENTORY, Set.of("branch_code", "product_code", "quantity", "unit", "reason")
    );

    private PilotCsvParser() {}

    public static ParsedCsv parse(ImportType type, byte[] bytes) {
        if (bytes == null || bytes.length == 0) throw new OnboardingImportException("CSV dosyası boş.");
        if (bytes.length > MAX_BYTES) throw new OnboardingImportException("CSV dosyası 2 MB sınırını aşıyor.");
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException exception) {
            throw new OnboardingImportException("CSV UTF-8 olmalıdır.");
        }
        if (!text.isEmpty() && text.charAt(0) == '\ufeff') text = text.substring(1);
        List<List<String>> records = records(text);
        if (records.isEmpty()) throw new OnboardingImportException("CSV başlık satırı eksik.");
        List<String> headers = records.getFirst().stream().map(PilotCsvParser::header).toList();
        if (headers.stream().anyMatch(String::isBlank) || new HashSet<>(headers).size() != headers.size())
            throw new OnboardingImportException("CSV başlıkları boş veya tekrarlı olamaz.");
        Set<String> unsupported = new LinkedHashSet<>(headers); unsupported.removeAll(HEADERS.get(type));
        if (!unsupported.isEmpty()) throw new OnboardingImportException("Desteklenmeyen CSV başlığı: " + unsupported.iterator().next());
        if (!headers.containsAll(REQUIRED.get(type))) throw new OnboardingImportException("Zorunlu CSV başlıkları eksik.");
        List<ParsedRow> rows = new ArrayList<>();
        for (int index = 1; index < records.size(); index++) {
            List<String> values = records.get(index);
            if (values.stream().allMatch(String::isBlank)) continue;
            if (values.size() != headers.size()) throw new OnboardingImportException("Satır " + (index + 1) + " sütun sayısı başlıkla uyuşmuyor.");
            Map<String, String> data = new LinkedHashMap<>();
            for (int column = 0; column < headers.size(); column++) data.put(headers.get(column), normalize(values.get(column)));
            rows.add(new ParsedRow(index + 1, data));
            if (rows.size() > MAX_ROWS) throw new OnboardingImportException("CSV 10.000 satır sınırını aşıyor.");
        }
        if (rows.isEmpty()) throw new OnboardingImportException("CSV veri satırı içermiyor.");
        return new ParsedCsv(headers, rows);
    }

    private static List<List<String>> records(String text) {
        List<List<String>> rows = new ArrayList<>(); List<String> row = new ArrayList<>();
        StringBuilder value = new StringBuilder(); boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') { value.append('"'); i++; }
                else if (c == '"') quoted = false;
                else value.append(c);
            } else if (c == '"') {
                if (!value.isEmpty()) throw new OnboardingImportException("Hatalı CSV tırnak kullanımı.");
                quoted = true;
            } else if (c == ';') { row.add(value.toString()); value.setLength(0); }
            else if (c == '\n') { row.add(value.toString()); value.setLength(0); rows.add(row); row = new ArrayList<>(); }
            else if (c != '\r') value.append(c);
        }
        if (quoted) throw new OnboardingImportException("Kapanmamış CSV tırnağı.");
        if (!value.isEmpty() || !row.isEmpty()) { row.add(value.toString()); rows.add(row); }
        return rows;
    }
    private static String header(String value) { return value.trim().toLowerCase(Locale.ROOT); }
    private static String normalize(String value) { return value == null ? "" : value.trim(); }
    public record ParsedCsv(List<String> headers, List<ParsedRow> rows) {}
    public record ParsedRow(int rowNumber, Map<String, String> data) {}
}
