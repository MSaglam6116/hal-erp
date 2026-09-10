package com.halerp.backend.subscription.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

@Service
public class SubscriptionReceiptStorage {
    public static final long MAX_BYTES = 2L * 1024 * 1024;
    private final Path root;

    public SubscriptionReceiptStorage(@Value("${halerp.subscription-receipts.directory:./var/subscription-receipts}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    public StoredReceipt store(UUID orderId, MultipartFile file) {
        ValidatedFile validated = validate(file);
        Path directory = orderDirectory(orderId);
        String key = UUID.randomUUID() + validated.extension();
        Path destination = contained(directory, key);
        try {
            Files.createDirectories(directory);
            Files.write(destination, validated.bytes(), StandardOpenOption.CREATE_NEW);
            return new StoredReceipt(key, validated.originalName(), validated.contentType(), validated.bytes().length,
                    validated.sha256());
        } catch (IOException exception) {
            try { Files.deleteIfExists(destination); } catch (IOException ignored) {}
            throw new SubscriptionOrderException(HttpStatus.INTERNAL_SERVER_ERROR, "Dekont saklanamadı.");
        }
    }

    public ReceiptResource read(UUID orderId, String storageKey, String contentType, long size, String sha256) {
        Path path = contained(orderDirectory(orderId), storageKey);
        if (!Files.isRegularFile(path)) throw new SubscriptionOrderException(HttpStatus.NOT_FOUND, "Dekont bulunamadı.");
        try {
            byte[] bytes = Files.readAllBytes(path);
            if (bytes.length != size || !digest(bytes).equals(sha256)) {
                throw new SubscriptionOrderException(HttpStatus.CONFLICT, "Dekont bütünlüğü doğrulanamadı.");
            }
        } catch (IOException exception) {
            throw new SubscriptionOrderException(HttpStatus.NOT_FOUND, "Dekont bulunamadı.");
        }
        return new ReceiptResource(new FileSystemResource(path), MediaType.parseMediaType(contentType), size);
    }

    public String digest(MultipartFile file) { return validate(file).sha256(); }

    public void delete(UUID orderId, String storageKey) {
        if (storageKey == null) return;
        try { Files.deleteIfExists(contained(orderDirectory(orderId), storageKey)); }
        catch (IOException ignored) {}
    }

    private Path orderDirectory(UUID orderId) {
        Path directory = root.resolve(orderId.toString()).normalize();
        if (!directory.startsWith(root)) throw invalid("Dekont saklama anahtarı geçersiz.");
        return directory;
    }

    private static Path contained(Path directory, String key) {
        if (key == null || key.contains("..") || key.contains("/") || key.contains("\\")) throw invalid("Dekont saklama anahtarı geçersiz.");
        Path path = directory.resolve(key).normalize();
        if (!path.startsWith(directory)) throw invalid("Dekont saklama anahtarı geçersiz.");
        return path;
    }

    private static ValidatedFile validate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw invalid("Dekont dosyası boş.");
        if (file.getSize() > MAX_BYTES) throw invalid("Dekont en fazla 2 MB olabilir.");
        String original = Optional.ofNullable(file.getOriginalFilename()).orElse("").replace('\\', '/');
        if (original.isBlank() || original.contains("..") || original.contains("/") || original.length() > 255) throw invalid("Dekont dosya adı geçersiz.");
        String contentType = Optional.ofNullable(file.getContentType()).orElse("").toLowerCase(Locale.ROOT);
        String lower = original.toLowerCase(Locale.ROOT);
        String extension;
        if (contentType.equals("application/pdf") && lower.endsWith(".pdf")) extension = ".pdf";
        else if (contentType.equals("image/jpeg") && (lower.endsWith(".jpg") || lower.endsWith(".jpeg"))) extension = ".jpg";
        else if (contentType.equals("image/png") && lower.endsWith(".png")) extension = ".png";
        else throw invalid("Yalnız PDF, JPEG veya PNG dekont desteklenir.");
        byte[] bytes;
        try { bytes = file.getBytes(); } catch (IOException exception) { throw invalid("Dekont okunamadı."); }
        boolean signature = contentType.equals("application/pdf") && ascii(bytes, "%PDF-")
                || contentType.equals("image/jpeg") && bytes.length >= 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255
                || contentType.equals("image/png") && bytes.length >= 8 && (bytes[0] & 255) == 137 && bytes[1] == 80 && bytes[2] == 78 && bytes[3] == 71 && bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10;
        if (!signature) throw invalid("Dekont içeriği bildirilen dosya türüyle uyuşmuyor.");
        return new ValidatedFile(bytes, contentType, extension, original, digest(bytes));
    }

    private static boolean ascii(byte[] bytes, String value) {
        if (bytes.length < value.length()) return false;
        for (int index = 0; index < value.length(); index++) if (bytes[index] != (byte) value.charAt(index)) return false;
        return true;
    }

    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }

    private static SubscriptionOrderException invalid(String message) {
        return new SubscriptionOrderException(HttpStatus.BAD_REQUEST, message);
    }

    private record ValidatedFile(byte[] bytes, String contentType, String extension, String originalName, String sha256) {}
    public record StoredReceipt(String storageKey, String originalName, String contentType, long size, String sha256) {}
    public record ReceiptResource(org.springframework.core.io.Resource resource, MediaType contentType, long size) {}
}
