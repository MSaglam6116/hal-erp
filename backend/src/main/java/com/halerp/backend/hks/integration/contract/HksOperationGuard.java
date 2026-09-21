package com.halerp.backend.hks.integration.contract;

import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

@Component
public class HksOperationGuard {
    private static final Set<HksOperation> PHASE_2_NETWORK_ALLOWLIST;

    static {
        EnumSet<HksOperation> operations = EnumSet.allOf(HksOperation.class);
        operations.removeIf(operation -> !operation.phase2Allowed());
        PHASE_2_NETWORK_ALLOWLIST = Set.copyOf(operations);
    }

    public void requireAllowed(HksOperation operation) {
        if (operation == null || !PHASE_2_NETWORK_ALLOWLIST.contains(operation)
                || operation.classification() == HksOperationClassification.WRITE) {
            throw new HksOperationBlockedException();
        }
    }

    public Set<HksOperation> allowedOperations() { return PHASE_2_NETWORK_ALLOWLIST; }
}
