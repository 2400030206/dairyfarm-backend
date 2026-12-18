package com.dairyfarm.controller;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth APIs")
public class AuthController {
    @Autowired private AuthService authService;
    @Autowired private UserService userService;

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Email a password reset link",
            description = "Accepts known and unknown email addresses alike. Links expire in ten minutes.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
            description = "Email delivery is unavailable")
    public void forgot(@Valid @RequestBody ForgotPasswordRequest request) {
        userService.requestPasswordReset(request.getEmail());
    }

    @PostMapping("/verify-reset-link")
    @Operation(summary = "Check the emailed link before showing the reset form",
            description = "Returns the verified address. Does not change the account or consume the link.")
    public ResponseEntity<VerifiedEmail> verify(@Valid @RequestBody VerifyResetLinkRequest request) {
        String email = userService.verifyResetLink(request.getToken());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new VerifiedEmail(email));
    }

    public record VerifiedEmail(String email) {}

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Reset password with an emailed link",
            description = "Rechecks the token and email. Success invalidates outstanding links and sessions.")
    public ResponseEntity<Void> reset(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Create a customer account")
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @Operation(summary = "Sign in as a customer or administrator")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
