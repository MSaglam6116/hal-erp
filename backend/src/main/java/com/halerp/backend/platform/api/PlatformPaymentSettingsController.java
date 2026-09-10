package com.halerp.backend.platform.api;

import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.application.PlatformPaymentSettingsService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/platform/payment-settings")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlatformPaymentSettingsController {
    private final PlatformPaymentSettingsService service;

    public PlatformPaymentSettingsController(PlatformPaymentSettingsService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<PlatformPaymentSettingsResponse> get() {
        var value = service.getPlatform();
        return value == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(value);
    }

    @PutMapping
    public PlatformPaymentSettingsResponse update(@Valid @RequestBody PlatformPaymentSettingsRequest request) {
        return service.update(request);
    }
}
