package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.security.Passwords;
import com.dairyfarm.security.JwtUtil;
import com.dairyfarm.service.*;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@Transactional
public class UserServiceImpl implements UserService {
    @Autowired private CurrentUser current;
    @Autowired private UserRepository users;
    @Autowired private PasswordResetMail resetMail;
    @Autowired private JwtUtil jwt;

    @Autowired private PasswordEncoder encoder;

    @Override
    public UserResponse getUserProfile() {
        return response(current.get());
    }

    @Override
    public UserResponse updateUserProfile(ProfileRequest request) {
        User user = current.lock();
        user.setFullName(request.getFullName().trim());
        user.setMobileNumber(request.getMobileNumber());
        return response(user);
    }

    @Override
    public void changePassword(ChangePasswordRequest request) {
        User user = current.lock();
        checkCurrentPassword(user, request.getCurrentPassword());
        Passwords.check(request.getNewPassword(), request.getConfirmPassword());
        user.setPassword(encoder.encode(request.getNewPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
    }

    @Override
    public void requestPasswordReset(String email) {
        resetMail.request(email.trim().toLowerCase(Locale.ROOT));
    }

    @Override
    @Transactional(readOnly = true)
    public String verifyResetLink(String token) {
        return resetAccount(token, false).getEmail();
    }

    @Override
    public void resetPassword(ResetPasswordRequest request) {
        Passwords.check(request.getNewPassword(), request.getConfirmPassword());
        User user = resetAccount(request.getToken(), true);
        if (!user.getEmail().equalsIgnoreCase(request.getEmail().trim())) throw invalidLink();
        user.setPassword(encoder.encode(request.getNewPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
    }

    private User resetAccount(String token, boolean lock) {
        Claims claims;
        long id;
        try {
            claims = jwt.verifyPasswordReset(token);
            id = Long.parseLong(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            throw invalidLink();
        }
        // Check the version under a row lock on submission so one link cannot be used twice.
        User user = (lock ? users.lockById(id) : users.findById(id)).orElseThrow(this::invalidLink);
        if (claims.getExpiration() == null || !Integer.valueOf(user.getTokenVersion()).equals(claims.get("version"))) {
            throw invalidLink();
        }
        return user;
    }

    private ApiException invalidLink() {
        return new ApiException("This reset link is invalid or expired. Request a new link.");
    }

    private void checkCurrentPassword(User user, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72
                || !encoder.matches(password, user.getPassword())) {
            throw new ApiException("Incorrect current password");
        }
    }

    private UserResponse response(User u) {
        return new UserResponse(
                u.getUserId(), u.getFullName(), u.getEmail(), u.getMobileNumber(), u.getRole());
    }
}
