package com.example.notification_service.config;

import org.springframework.context.annotation.Configuration;
import lombok.RequiredArgsConstructor;


import org.springframework.context.annotation.Bean;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.example.notification_service.security.JwtAuthenticationFilter;


@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
            .csrf(csrf -> csrf.disable())

            .authorizeHttpRequests(auth -> auth

                 // Public monitoring endpoints
                .requestMatchers(
                    "/actuator/health",
                    "/actuator/health/**",
                    "/actuator/info"
                ).permitAll()

                .anyRequest()
                .authenticated()
            )

            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            .exceptionHandling(exception -> exception
                .authenticationEntryPoint((request, response, authException) -> {

                    response.setStatus(HttpStatus.UNAUTHORIZED.value());

                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);

                    response.getWriter().write(
                        """
                        {
                        "status": 401,
                        "error": "Unauthorized",
                        "message": "Valid access token is required"
                        }
                        """
                    );
                })
            )

            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
