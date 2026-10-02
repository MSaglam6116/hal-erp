package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.HksResourceNotFoundException;
import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.application.port.HksReferenceGateway;
import com.halerp.backend.hks.domain.HksAccount;
import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.contract.HksOperationClassification;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class HksSoapGatewayAdapter implements HksReferenceGateway, HksQueryGateway {
    private final HksAccountRepository accountRepository;
    private final CurrentUser currentUser;
    private final HksReadOnlySoapClient client;
    private final HksSoapRequestFactory requestFactory = new HksSoapRequestFactory();

    public HksSoapGatewayAdapter(HksAccountRepository accountRepository, CurrentUser currentUser,
                                 HksReadOnlySoapClient client) {
        this.accountRepository = accountRepository;
        this.currentUser = currentUser;
        this.client = client;
    }

    @Override
    public ReferenceResult fetch(ReferenceQuery query) {
        HksOperation operation = HksOperation.byDataset(query.dataset())
                .filter(value -> value.classification() == HksOperationClassification.REFERENCE)
                .orElseThrow(() -> new IllegalArgumentException("Unknown HKS reference dataset"));
        HksSoapResponse response = invoke(query.accountId(), operation, query.criteria());
        return new ReferenceResult(response.rows().stream().map(row -> reference(operation, row)).toList(),
                response.truncated());
    }

    @Override
    public QueryResult query(QueryRequest request) {
        HksOperation operation = HksOperation.byOperationName(request.queryType())
                .filter(value -> value.classification() == HksOperationClassification.READ)
                .orElseThrow(() -> new IllegalArgumentException("Unknown or non-readable HKS query operation"));
        UUID organizationId = request.organizationId() == null ? currentUser.organizationId() : request.organizationId();
        HksSoapResponse response = invoke(organizationId, request.accountId(), operation, request.criteria());
        return new QueryResult(response.rows(), response.truncated(), response.envelopeErrorCodes());
    }

    public HksSoapResponse invoke(UUID accountId, HksOperation operation, Map<String, String> criteria) {
        return invoke(currentUser.organizationId(), accountId, operation, criteria);
    }

    private HksSoapResponse invoke(UUID organizationId, UUID accountId, HksOperation operation, Map<String, String> criteria) {
        HksAccount account = accountRepository.findByIdAndOrganizationId(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        return client.invoke(account, requestFactory.create(operation, criteria));
    }

    private static ReferenceEntry reference(HksOperation operation, QueryRow row) {
        Map<String, String> values = new LinkedHashMap<>();
        row.values().forEach((name, value) -> {
            if (value.presence() == ValuePresence.VALUE) values.put(name, value.lexicalValue());
        });
        String id = switch (operation) {
            case URUN_MIKTAR_BIRIMLERI -> compound(values.get("UrunId"), values.get("MiktarBirimId"));
            default -> values.get("Id");
        };
        if (id == null || id.isBlank()) {
            throw new HksIntegrationException(HksFailureCategory.DATA_QUALITY_ERROR,
                    "HKS reference entry has no external identity");
        }
        String displayName = first(values, "BelgeTipiAdi", "BildirimTuruAdi", "SifatAdi", "IlAdi", "IlceAdi",
                "BeldeAdi", "UlkeAdi", "IsletmeTuruAdi", "MalinNiteligiAdi", "UretimSekliAdi", "UrunBirimAdi",
                "UrunCinsiAdi", "MiktarBirimAd", "UrunAdi");
        String code = values.get("UrunKodu");
        Map<String, String> attributes = new LinkedHashMap<>(values);
        attributes.remove("Id");
        attributes.values().removeIf(Objects::isNull);
        return new ReferenceEntry(id, code, displayName, attributes);
    }

    private static String compound(String left, String right) {
        if (left == null || right == null) return null;
        return left + ":" + right;
    }
    private static String first(Map<String, String> values, String... keys) {
        for (String key : keys) if (values.get(key) != null) return values.get(key);
        return null;
    }
}
