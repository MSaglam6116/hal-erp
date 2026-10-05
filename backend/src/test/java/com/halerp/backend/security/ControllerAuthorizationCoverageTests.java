package com.halerp.backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The URL rule for {@code /api/**} admits every organization role, so each endpoint must additionally declare its
 * own {@code @PreAuthorize}. A new endpoint added without one fails this test instead of silently being open to all.
 */
class ControllerAuthorizationCoverageTests {
    /** Endpoints that are intentionally reachable without a role check (unauthenticated login, own-session calls). */
    private static final Set<String> PUBLIC_ENDPOINTS = Set.of(
            "AuthController.login", "PlatformAuthController.login", "AuthController.changePassword",
            "AuthController.me");

    @Test
    void everyEndpointDeclaresMethodLevelAuthorization() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<String> unprotected = new ArrayList<>();
        int endpoints = 0;
        for (BeanDefinition definition : scanner.findCandidateComponents("com.halerp.backend")) {
            Class<?> type = Class.forName(definition.getBeanClassName());
            // Production endpoints only: test fixtures live in a separate compiled output root.
            if (!type.getProtectionDomain().getCodeSource().getLocation().equals(
                    com.halerp.backend.BackendApplication.class.getProtectionDomain().getCodeSource().getLocation())) continue;
            boolean classLevel = AnnotatedElementUtils.hasAnnotation(type, PreAuthorize.class);
            for (Method method : type.getDeclaredMethods()) {
                if (!Modifier.isPublic(method.getModifiers()) || method.isSynthetic()
                        || !AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) continue;
                endpoints++;
                String name = type.getSimpleName() + "." + method.getName();
                if (!classLevel && !AnnotatedElementUtils.hasAnnotation(method, PreAuthorize.class)
                        && !PUBLIC_ENDPOINTS.contains(name)) unprotected.add(name);
            }
        }
        assertTrue(endpoints > 100, "controller scan found only " + endpoints + " endpoints");
        assertTrue(unprotected.isEmpty(), "Endpoints without @PreAuthorize: " + unprotected);
    }
}
