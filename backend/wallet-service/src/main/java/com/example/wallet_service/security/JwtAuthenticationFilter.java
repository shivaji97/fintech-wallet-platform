package com.example.wallet_service.security;

import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    private static final Logger log =
        LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String jwt = authHeader.substring(7);

        try {
            if (jwtService.isAccessTokenValid(jwt)
        && SecurityContextHolder.getContext().getAuthentication() == null) {

    Long userId = jwtService.extractUserId(jwt);
    String role = jwtService.extractRole(jwt);

    if (userId != null && role != null && !role.isBlank()) {

        var authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + role)
        );

        var authentication = new UsernamePasswordAuthenticationToken(
                userId,
                null,
                authorities
        );

        authentication.setDetails(
                new WebAuthenticationDetailsSource()
                        .buildDetails(request)
        );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
                log.info("JWT authentication successful for userId={}", userId);
    }else {
            log.warn("JWT rejected: userId or role claim is missing");
        }

    } else {
    log.warn(
        "JWT authentication skipped. URI={}, tokenValid={}, alreadyAuthenticated={}",
        request.getRequestURI(),
        jwtService.isAccessTokenValid(jwt),
        SecurityContextHolder.getContext().getAuthentication() != null
    );
}

        } catch (JwtException | IllegalArgumentException exception) {
            log.error("JWT validation exception: {}",
            exception.getClass().getSimpleName());
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
