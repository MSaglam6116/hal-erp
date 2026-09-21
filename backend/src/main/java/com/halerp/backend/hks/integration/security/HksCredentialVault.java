package com.halerp.backend.hks.integration.security;

import com.halerp.backend.hks.domain.EncryptedHksCredentials;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

@Component
public class HksCredentialVault {
    private final SecretCipher cipher;
    public HksCredentialVault(SecretCipher cipher) { this.cipher = cipher; }

    public EncryptedHksCredentials seal(HksCredentials credentials) {
        byte[] encoded = encode(credentials);
        try { return cipher.encrypt(encoded); }
        finally { Arrays.fill(encoded, (byte) 0); }
    }

    public HksCredentials open(EncryptedHksCredentials encrypted) {
        byte[] encoded = cipher.decrypt(encrypted);
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(encoded))) {
            HksCredentials credentials = new HksCredentials(read(input), read(input), read(input));
            if (input.available() != 0) throw new IllegalStateException("Invalid credential payload");
            return credentials;
        } catch (IOException exception) {
            throw new IllegalStateException("Invalid credential payload");
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    private static byte[] encode(HksCredentials credentials) {
        try (ByteArrayOutputStream buffer = new ByteArrayOutputStream();
             DataOutputStream output = new DataOutputStream(buffer)) {
            write(output, credentials.username());
            write(output, credentials.password());
            write(output, credentials.servicePassword());
            return buffer.toByteArray();
        } catch (IOException impossible) { throw new IllegalStateException("Credential encoding failed"); }
    }
    private static void write(DataOutputStream output, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        output.writeInt(bytes.length);
        output.write(bytes);
        Arrays.fill(bytes, (byte) 0);
    }
    private static String read(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length < 1 || length > 4096) throw new IOException("Invalid length");
        byte[] bytes = input.readNBytes(length);
        if (bytes.length != length) throw new EOFException();
        try { return new String(bytes, StandardCharsets.UTF_8); }
        finally { Arrays.fill(bytes, (byte) 0); }
    }
}
