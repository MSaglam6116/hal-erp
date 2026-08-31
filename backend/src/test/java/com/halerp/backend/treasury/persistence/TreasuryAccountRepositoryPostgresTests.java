package com.halerp.backend.treasury.persistence;

import com.halerp.backend.BackendApplication;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.treasury.domain.TreasuryAccount;
import com.halerp.backend.treasury.domain.TreasuryAccountType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = BackendApplication.class)
@Transactional
class TreasuryAccountRepositoryPostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired TreasuryAccountRepository accounts;

    @Test
    void locksTwoAccountsInDeterministicOrder() {
        Organization organization = organizations.save(
                new Organization("Treasury lock test", "TRLOCK-" + UUID.randomUUID()));
        TreasuryAccount first = accounts.save(new TreasuryAccount(
                organization, null, "A-" + UUID.randomUUID(), "Account A", TreasuryAccountType.CASH));
        TreasuryAccount second = accounts.save(new TreasuryAccount(
                organization, null, "B-" + UUID.randomUUID(), "Account B", TreasuryAccountType.CASH));
        accounts.flush();

        List<TreasuryAccount> locked = accounts.findAllByIdForUpdate(List.of(second.getId(), first.getId()));

        assertThat(locked).extracting(TreasuryAccount::getId)
                .containsExactlyInAnyOrder(first.getId(), second.getId());
        assertThat(locked).isSortedAccordingTo((left, right) ->
                left.getId().toString().compareTo(right.getId().toString()));
    }
}
