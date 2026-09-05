package com.halerp.backend.user.api;

import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import com.halerp.backend.user.api.dto.*;
import com.halerp.backend.user.application.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.*;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class UserController {
    private final UserService userService;
    public UserController(UserService userService) { this.userService = userService; }
    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse response = userService.create(request);
        return ResponseEntity.created(URI.create("/api/users/" + response.id())).body(response);
    }
    @GetMapping public List<UserResponse> findAll() { return userService.findAll(); }
    @GetMapping("/{id}") public UserResponse findById(@PathVariable UUID id) { return userService.findById(id); }
    @PatchMapping("/{id}/active")
    public UserResponse updateActive(@PathVariable UUID id, @Valid @RequestBody UpdateActiveRequest request) {
        return userService.updateActive(id, request.active());
    }
    @PutMapping("/{id}/access")
    public UserResponse updateAccess(@PathVariable UUID id, @Valid @RequestBody UpdateUserAccessRequest request) {
        return userService.updateAccess(id, request);
    }
    @PutMapping("/{id}/profile")
    public UserResponse updateProfile(@PathVariable UUID id, @Valid @RequestBody UpdateUserProfileRequest request) {
        return userService.updateProfile(id, request);
    }
    @PostMapping("/{id}/reset-password")
    public ResponseEntity<Void> resetPassword(@PathVariable UUID id,
                                              @Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(id, request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
