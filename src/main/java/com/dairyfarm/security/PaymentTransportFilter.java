package com.dairyfarm.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Profile("prod")
public class PaymentTransportFilter extends OncePerRequestFilter {
    // The production ingress terminates TLS and sets the forwarded protocol.
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws IOException, ServletException {
        String path = request.getRequestURI();
        if (!request.isSecure() && (path.startsWith("/api/payments/")
                || path.startsWith("/api/orders/") || path.startsWith("/api/admin/payments")
                || path.startsWith("/api/admin/orders/"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "HTTPS required");
            return;
        }
        chain.doFilter(request, response);
    }
}
