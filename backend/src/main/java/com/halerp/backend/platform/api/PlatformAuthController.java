package com.halerp.backend.platform.api;

import com.halerp.backend.auth.api.dto.LoginResponse;
import com.halerp.backend.auth.api.dto.PlatformLoginRequest;
import com.halerp.backend.auth.application.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/platform/auth")
public class PlatformAuthController {
    private final AuthService authService;

    public PlatformAuthController(AuthService authService) { this.authService = authService; }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody PlatformLoginRequest request, jakarta.servlet.http.HttpServletRequest http) {
        return authService.platformLogin(request, http.getRemoteAddr());
    }
}
