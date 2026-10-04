package com.halerp.backend.organization.application;

import com.halerp.backend.organization.domain.BusinessMode;
import com.halerp.backend.organization.domain.OperatingModePolicy;

public class OperatingModeViolationException extends RuntimeException {
    public OperatingModeViolationException(BusinessMode mode, OperatingModePolicy policy) {
        super(mode == BusinessMode.COMMISSION_AGENT
                ? "Bu şubede komisyon / emanet işlemleri yapılamaz. Uygun bir şube seçin veya yöneticinizden şubenin çalışma modelini kontrol etmesini isteyin."
                : "Bu şubede satın alma / tüccar işlemleri yapılamaz. Uygun bir şube seçin veya yöneticinizden şubenin çalışma modelini kontrol etmesini isteyin.");
    }
}
