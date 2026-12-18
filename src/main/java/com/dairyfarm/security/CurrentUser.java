package com.dairyfarm.security;

import com.dairyfarm.entity.User;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    @Autowired private UserRepository users;

    public Long id() {
        return Long.valueOf(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    public User get() {
        return users.findById(id()).orElseThrow(() -> new ResourceNotFoundException("Account"));
    }

    public User lock() {
        return users.lockById(id()).orElseThrow(() -> new ResourceNotFoundException("Account"));
    }

    public boolean isAdmin() {
        return get().getRole() == Role.ROLE_ADMIN;
    }

    public void checkOwner(User owner) {
        if (!owner.getUserId().equals(id())) {
            throw new ResourceNotFoundException("Resource");
        }
    }
}
