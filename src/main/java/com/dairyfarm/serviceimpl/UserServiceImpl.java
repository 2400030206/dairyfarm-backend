package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.security.Passwords;
import com.dairyfarm.security.RecoveryAttempts;
import com.dairyfarm.security.RecoveryKeys;
import com.dairyfarm.service.*;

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
    @Autowired private RecoveryAttempts recoveryAttempts;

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
    public String createRecoveryKey(RecoveryKeyRequest request) {
        User user = current.lock();
        checkCurrentPassword(user, request.getCurrentPassword());
        String key = RecoveryKeys.create();
        user.setRecoveryKeyHash(RecoveryKeys.hash(key));
        return key;
    }

    @Override
    public void resetPassword(ResetPasswordRequest request) {
        Passwords.check(request.getNewPassword(), request.getConfirmPassword());
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        recoveryAttempts.check(email);
        // Hold the row lock through commit so concurrent requests cannot reuse the key.
        User user = users.lockByEmail(email).orElse(null);
        if (user == null || !email.equals(user.getEmail())
                || !RecoveryKeys.matches(request.getRecoveryKey(), user.getRecoveryKeyHash())) {
            throw new ApiException("The email or recovery key is incorrect.");
        }
        user.setRecoveryKeyHash(null);
        user.setPassword(encoder.encode(request.getNewPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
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
