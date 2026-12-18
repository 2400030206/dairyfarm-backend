package com.dairyfarm.security;

import com.dairyfarm.entity.User;
import com.dairyfarm.repository.UserRepository;

import io.jsonwebtoken.JwtException;

import jakarta.servlet.*;
import jakarta.servlet.http.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtFilter extends OncePerRequestFilter {
    @Autowired private JwtUtil jwt;
    @Autowired private UserRepository users;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                var claims = jwt.verify(header.substring(7));
                User user = users.findById(Long.valueOf(claims.getSubject())).orElse(null);
                // Reload roles and check the password-change version on every request.
                if (user != null
                        && claims.getExpiration() != null
                        && Integer.valueOf(user.getTokenVersion())
                                .equals(claims.get("version", Integer.class))) {
                    var authority = new SimpleGrantedAuthority(user.getRole().name());
                    var auth =
                            new UsernamePasswordAuthenticationToken(
                                    user.getUserId().toString(), null, List.of(authority));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (JwtException | IllegalArgumentException ex) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
