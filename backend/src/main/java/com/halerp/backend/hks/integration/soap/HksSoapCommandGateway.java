package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.HksResourceNotFoundException;
import com.halerp.backend.hks.application.port.HksCommandGateway;
import com.halerp.backend.hks.domain.HksAccount;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import org.springframework.stereotype.Component;

@Component
public class HksSoapCommandGateway implements HksCommandGateway {
    private final HksAccountRepository accounts;
    private final HksWriteSoapClient client;

    public HksSoapCommandGateway(HksAccountRepository accounts, HksWriteSoapClient client) {
        this.accounts = accounts; this.client = client;
    }

    @Override public CommandResult submit(CommandRequest request) {
        HksAccount account = accounts.findByIdAndOrganizationId(request.accountId(), request.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
        return client.submit(account, request);
    }
}
