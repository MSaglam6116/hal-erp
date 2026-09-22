package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.contract.HksOperationBlockedException;
import org.springframework.stereotype.Component;

@Component
public class HksWriteOperationGuard {
    public void requireAllowed(HksOperation operation) {
        if (operation != HksOperation.BILDIRIM_KAYDET) throw new HksOperationBlockedException();
    }
}
