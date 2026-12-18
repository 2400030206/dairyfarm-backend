package com.dairyfarm.security;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Autowired private JwtFilter filter;
    @Autowired private ObjectMapper mapper;
    @Autowired private Clock clock;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
            throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public FilterRegistrationBean<JwtFilter> jwtRegistration() {
        var registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // Only bearer tokens authenticate requests. No cookies or server sessions are used.
        return http.csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        auth ->
                                auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                                        .permitAll()
                                        .requestMatchers(
                                                "/swagger-ui/**",
                                                "/v3/api-docs/**",
                                                "/swagger-ui.html")
                                        .permitAll()
                                        .requestMatchers(
                                                HttpMethod.POST,
                                                "/api/auth/register",
                                                "/api/auth/login",
                                                "/api/auth/reset-password",
                                                "/api/payments/webhook")
                                        .permitAll()
                                        .requestMatchers(
                                                HttpMethod.GET,
                                                "/api/products/**",
                                                "/api/categories/**",
                                                "/api/reviews/product/**")
                                        .permitAll()
                                        .requestMatchers(HttpMethod.POST, "/api/users/recovery-key")
                                        .hasAnyRole("USER", "ADMIN")
                                        .requestMatchers("/api/admin/**")
                                        .hasRole("ADMIN")
                                        .requestMatchers(HttpMethod.GET, "/api/orders/*/invoice")
                                        .hasAnyRole("ADMIN", "USER")
                                        .requestMatchers(
                                                "/api/users/**",
                                                "/api/cart/**",
                                                "/api/orders/**",
                                                "/api/addresses/**",
                                                "/api/subscriptions/**",
                                                "/api/payments/**",
                                                "/api/reviews/**",
                                                "/api/wishlist/**",
                                                "/api/notifications/**",
                                                "/api/coupons/**")
                                        .hasRole("USER")
                                        .anyRequest()
                                        .denyAll())
                .exceptionHandling(
                        errors ->
                                errors.authenticationEntryPoint(
                                                (req, res, ex) ->
                                                        error(res, 401, "Authentication required"))
                                        .accessDeniedHandler(
                                                (req, res, ex) -> error(res, 403, "Access denied")))
                .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    private void error(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(code);
        response.setContentType("application/json");
        mapper.writeValue(
                response.getOutputStream(),
                new ErrorResponse(code, message, LocalDateTime.now(clock)));
    }
}
