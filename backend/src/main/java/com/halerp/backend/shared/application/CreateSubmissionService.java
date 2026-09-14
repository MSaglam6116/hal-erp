package com.halerp.backend.shared.application;

import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Supplier;

/** Explicitly used by create endpoints, after their normal authorization and validation. */
@Service
public class CreateSubmissionService {
    private final JdbcTemplate jdbc;
    private final CurrentUser current;
    private final ObjectMapper json;

    public CreateSubmissionService(JdbcTemplate jdbc, CurrentUser current, ObjectMapper json) {
        this.jdbc = jdbc;
        this.current = current;
        this.json = json;
    }

    /** The claim, business mutation, audit and result commit or roll back together. */
    @Transactional
    public <T> T execute(UUID key, String operation, Object request, Class<T> responseType, Supplier<T> create) {
        if (key == null) return create.get(); // Compatible with existing API clients.
        UUID organization = current.organizationId(), actor = current.userId();
        String fingerprint = fingerprint(json.writeValueAsBytes(request));
        int inserted = jdbc.update("""
                insert into create_submissions (id, organization_id, actor_user_id, operation, request_key, request_hash)
                values (?, ?, ?, ?, ?, ?) on conflict (organization_id, actor_user_id, operation, request_key) do nothing
                """, UUID.randomUUID(), organization, actor, operation, key, fingerprint);
        // PostgreSQL waits for a concurrent claimant to commit/roll back before resolving the conflict.
        if (inserted == 0) {
            return jdbc.queryForObject("""
                    select request_hash, response_json from create_submissions
                    where organization_id=? and actor_user_id=? and operation=? and request_key=?
                    """, (row, index) -> {
                if (!fingerprint.equals(row.getString("request_hash"))) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Gönderim anahtarı farklı bilgilerle kullanılamaz. Formu yeniden açın.");
                }
                String response = row.getString("response_json");
                if (response == null) throw new IllegalStateException("Create submission has no committed result");
                return json.readValue(response, responseType);
            }, organization, actor, operation, key);
        }
        T result = create.get();
        jdbc.update("""
                update create_submissions set response_json=cast(? as jsonb)
                where organization_id=? and actor_user_id=? and operation=? and request_key=?
                """, json.writeValueAsString(result), organization, actor, operation, key);
        return result;
    }

    private static String fingerprint(byte[] value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
