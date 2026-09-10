package com.halerp.backend.subscriptionorder;

import com.halerp.backend.subscription.application.SubscriptionOrderException;
import com.halerp.backend.subscription.application.SubscriptionReceiptStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SubscriptionReceiptStorageTests {
    @TempDir Path directory;

    @Test
    void validReceiptIsStoredWithServerKeyReadAndDeleted() throws Exception {
        SubscriptionReceiptStorage storage = new SubscriptionReceiptStorage(directory.toString());
        UUID orderId = UUID.randomUUID();
        byte[] pdf = "%PDF-1.7\nfixture".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

        var stored = storage.store(orderId,
                new MockMultipartFile("receipt", "transfer.pdf", "application/pdf", pdf));

        assertThat(stored.storageKey()).endsWith(".pdf").doesNotContain("transfer");
        assertThat(stored.originalName()).isEqualTo("transfer.pdf");
        assertThat(stored.contentType()).isEqualTo("application/pdf");
        assertThat(stored.size()).isEqualTo(pdf.length);
        var resource = storage.read(orderId, stored.storageKey(), stored.contentType(), stored.size(), stored.sha256());
        assertThat(resource.resource().exists()).isTrue();
        assertThat(resource.contentType().toString()).isEqualTo("application/pdf");
        assertThat(resource.size()).isEqualTo(pdf.length);
        Files.write(directory.resolve(orderId.toString()).resolve(stored.storageKey()), "%PDF-1.7\nchanged".getBytes());
        assertThatThrownBy(() -> storage.read(orderId, stored.storageKey(), stored.contentType(), stored.size(), stored.sha256()))
                .isInstanceOfSatisfying(SubscriptionOrderException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT));

        storage.delete(orderId, stored.storageKey());
        assertThatThrownBy(() -> storage.read(orderId, stored.storageKey(), stored.contentType(), stored.size(), stored.sha256()))
                .isInstanceOfSatisfying(SubscriptionOrderException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void receiptValidationRejectsPathMimeSignatureAndSizeMismatches() {
        SubscriptionReceiptStorage storage = new SubscriptionReceiptStorage(directory.toString());
        UUID orderId = UUID.randomUUID();

        assertInvalid(storage, orderId,
                new MockMultipartFile("receipt", "../transfer.pdf", "application/pdf", "%PDF-x".getBytes()));
        assertInvalid(storage, orderId,
                new MockMultipartFile("receipt", "transfer.exe", "application/pdf", "%PDF-x".getBytes()));
        assertInvalid(storage, orderId,
                new MockMultipartFile("receipt", "transfer.pdf", "text/plain", "%PDF-x".getBytes()));
        assertInvalid(storage, orderId,
                new MockMultipartFile("receipt", "transfer.pdf", "application/pdf", "not-a-pdf".getBytes()));
        assertInvalid(storage, orderId,
                new MockMultipartFile("receipt", "large.png", "image/png",
                        new byte[(int) SubscriptionReceiptStorage.MAX_BYTES + 1]));
        assertThat(directory).isEmptyDirectory();
    }

    private static void assertInvalid(SubscriptionReceiptStorage storage, UUID orderId, MockMultipartFile file) {
        assertThatThrownBy(() -> storage.store(orderId, file))
                .isInstanceOfSatisfying(SubscriptionOrderException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
