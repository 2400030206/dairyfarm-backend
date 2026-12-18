package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.dairyfarm.config.AdminInitializer;
import com.dairyfarm.enums.Role;
import com.dairyfarm.repository.UserRepository;

import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AdminInitializerTest {
    @Test
    void neverPromotesAnExistingCustomer() {
        var users = mock(UserRepository.class);
        when(users.existsByRole(Role.ROLE_ADMIN)).thenReturn(false);
        when(users.existsByEmail("customer@example.com")).thenReturn(true);
        AdminInitializer admin = new AdminInitializer();
        ReflectionTestUtils.setField(admin, "users", users);
        ReflectionTestUtils.setField(admin, "validator", mock(Validator.class));
        ReflectionTestUtils.setField(admin, "email", "CUSTOMER@example.com");
        ReflectionTestUtils.setField(admin, "password", "test-password");
        assertThrows(IllegalStateException.class, admin::run);
        verify(users, never()).save(any());
    }
}
