package com.halerp.backend.organization.domain;

import com.halerp.backend.organization.application.OperatingModeViolationException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

class BranchOperatingModeTests {
    @Test void defaultsToTraderOnlyAndRejectsConsignment() {
        Branch branch = branch();
        assertThat(branch.getOperatingModePolicy()).isEqualTo(OperatingModePolicy.TRADER_ONLY);
        assertThat(branch.getDefaultBusinessMode()).isEqualTo(BusinessMode.TRADER);
        branch.requireAllowed(BusinessMode.TRADER);
        assertThatThrownBy(() -> branch.requireAllowed(BusinessMode.COMMISSION_AGENT))
                .isInstanceOf(OperatingModeViolationException.class)
                .hasMessageContaining("komisyon / emanet").hasMessageContaining("Uygun bir şube seçin")
                .hasMessageNotContaining("COMMISSION_AGENT").hasMessageNotContaining("TRADER_ONLY");
    }

    @Test void commissionOnlyAndMixedPoliciesEnforceAllowedModesAndDefaults() {
        Branch branch = branch();
        branch.configureOperatingMode(OperatingModePolicy.COMMISSION_AGENT_ONLY, BusinessMode.COMMISSION_AGENT);
        branch.requireAllowed(BusinessMode.COMMISSION_AGENT);
        assertThatThrownBy(() -> branch.requireAllowed(BusinessMode.TRADER))
                .isInstanceOf(OperatingModeViolationException.class)
                .hasMessageContaining("satın alma / tüccar").hasMessageNotContaining("COMMISSION_AGENT_ONLY");
        branch.configureOperatingMode(OperatingModePolicy.MIXED, BusinessMode.TRADER);
        assertThat(branch.allows(BusinessMode.TRADER)).isTrue();
        assertThat(branch.allows(BusinessMode.COMMISSION_AGENT)).isTrue();
        branch.configureOperatingMode(OperatingModePolicy.MIXED, BusinessMode.COMMISSION_AGENT);
        assertThat(branch.getDefaultBusinessMode()).isEqualTo(BusinessMode.COMMISSION_AGENT);
    }

    @Test void singleModePolicyCannotHaveContradictoryDefault() {
        Branch branch = branch();
        assertThatThrownBy(() -> branch.configureOperatingMode(
                OperatingModePolicy.TRADER_ONLY, BusinessMode.COMMISSION_AGENT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> branch.configureOperatingMode(
                OperatingModePolicy.COMMISSION_AGENT_ONLY, BusinessMode.TRADER))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Branch branch() {
        return new Branch(mock(Company.class), "Main", "MAIN", "Istanbul", null, null, null);
    }
}
