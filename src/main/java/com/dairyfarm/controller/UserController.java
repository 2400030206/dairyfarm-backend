package com.dairyfarm.controller;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@Tag(name = "User APIs")
public class UserController {
    @Autowired private UserService userService;

    @Operation(summary = "Create or replace my single-use recovery key",
            description = "Customers and admins must sign in and confirm their current password. "
                    + "Save the returned key privately. It is displayed only once.")
    @PostMapping("/recovery-key")
    public ResponseEntity<RecoveryKeyResponse> recoveryKey(@Valid @RequestBody RecoveryKeyRequest request) {
        String key = userService.createRecoveryKey(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new RecoveryKeyResponse(key));
    }

    @Operation(summary = "View my profile")
    @GetMapping("/profile")
    public ResponseEntity<UserResponse> getUserProfile() {
        return ResponseEntity.ok(userService.getUserProfile());
    }

    @Operation(summary = "Update name and phone")
    @PutMapping("/profile")
    public ResponseEntity<UserResponse> updateUserProfile(
            @Valid @RequestBody ProfileRequest request) {
        return ResponseEntity.ok(userService.updateUserProfile(request));
    }

    @Operation(summary = "Change password and invalidate tokens")
    @PutMapping("/change-password")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(request);
        return ResponseEntity.noContent().build();
    }
}
