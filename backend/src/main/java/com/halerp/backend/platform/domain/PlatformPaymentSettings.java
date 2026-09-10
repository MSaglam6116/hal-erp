package com.halerp.backend.platform.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "platform_payment_settings")
public class PlatformPaymentSettings {
    public static final String KEY = "SUBSCRIPTION_BANK_TRANSFER";
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "setting_key", nullable = false, unique = true, length = 40) private String settingKey;
    @Column(name = "account_holder_name", nullable = false, length = 150) private String accountHolderName;
    @Column(name = "bank_name", nullable = false, length = 150) private String bankName;
    @Column(nullable = false, length = 34) private String iban;
    @Column(name = "account_details", length = 300) private String accountDetails;
    @Column(name = "instruction_text", nullable = false, length = 2000) private String instructionText;
    @Column(nullable = false) private boolean active;
    @Column(name = "updated_by", nullable = false) private UUID updatedBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected PlatformPaymentSettings() {}

    public PlatformPaymentSettings(String accountHolderName, String bankName, String iban,
                                   String accountDetails, String instructionText, boolean active,
                                   UUID actor, Instant now) {
        settingKey = KEY;
        createdAt = now;
        update(accountHolderName, bankName, iban, accountDetails, instructionText, active, actor, now);
    }

    public void update(String accountHolderName, String bankName, String iban, String accountDetails,
                       String instructionText, boolean active, UUID actor, Instant now) {
        String normalizedIban = Objects.requireNonNull(iban).replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        if (accountHolderName == null || accountHolderName.isBlank() || accountHolderName.trim().length() > 150
                || bankName == null || bankName.isBlank() || bankName.trim().length() > 150
                || !validTurkishIban(normalizedIban)
                || instructionText == null || instructionText.isBlank() || instructionText.trim().length() > 2000
                || (accountDetails != null && accountDetails.trim().length() > 300)) {
            throw new IllegalArgumentException("Banka ve ödeme talimatı bilgileri geçersiz.");
        }
        this.accountHolderName = accountHolderName.trim(); this.bankName = bankName.trim(); this.iban = normalizedIban;
        this.accountDetails = text(accountDetails); this.instructionText = instructionText.trim(); this.active = active;
        this.updatedBy = Objects.requireNonNull(actor); this.updatedAt = Objects.requireNonNull(now);
    }

    private static boolean validTurkishIban(String value) {
        if (!value.matches("TR[0-9]{24}")) return false;
        String rearranged = value.substring(4) + "2927" + value.substring(2, 4);
        int remainder = 0;
        for (int index = 0; index < rearranged.length(); index++) remainder = (remainder * 10 + rearranged.charAt(index) - '0') % 97;
        return remainder == 1;
    }
    private static String text(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public UUID getId() { return id; }
    public String getAccountHolderName() { return accountHolderName; }
    public String getBankName() { return bankName; }
    public String getIban() { return iban; }
    public String getAccountDetails() { return accountDetails; }
    public String getInstructionText() { return instructionText; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
