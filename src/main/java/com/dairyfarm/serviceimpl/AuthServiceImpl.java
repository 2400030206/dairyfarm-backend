package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.JwtUtil;
import com.dairyfarm.security.Passwords;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Transactional
public class AuthServiceImpl implements AuthService {
    @Autowired private UserRepository users;

    @Autowired private PasswordEncoder encoder;

    @Autowired private AuthenticationManager manager;

    @Autowired private JwtUtil jwt;

    @Override
    public UserResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        Passwords.check(request.getPassword(), request.getConfirmPassword());
        if (users.existsByEmail(email)) {
            throw new ApiException(409, "Email already registered");
        }
        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setMobileNumber(request.getMobileNumber());
        user.setRole(Role.ROLE_USER);
        user.setPassword(encoder.encode(request.getPassword()));
        users.save(user);
        return new UserResponse(
                user.getUserId(),
                user.getFullName(),
                email,
                user.getMobileNumber(),
                user.getRole());
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (request.getPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(401, "Invalid credentials");
        }
        manager.authenticate(new UsernamePasswordAuthenticationToken(email, request.getPassword()));
        User user =
                users.findByEmail(email)
                        .orElseThrow(() -> new ApiException(401, "Invalid credentials"));
        return new LoginResponse(
                "Login successful", jwt.issue(user), user.getUserId(), user.getRole());
    }
}
