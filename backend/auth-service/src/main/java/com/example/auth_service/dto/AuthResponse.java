package com.example.auth_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.time.LocalDate;

@Data
@AllArgsConstructor
public class AuthResponse {

    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private Long userId;
    private String email;
    private String role;
    boolean enabled;
    LocalDate createdAt;

    public AuthResponse(String accessToken, String refreshToken,String role, Long userId, String email, boolean enabled, LocalDate createdAt) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.tokenType = "Bearer";
        this.role = role;
        this.userId = userId;
        this.email = email;
        this.enabled = enabled;
        this.createdAt = createdAt;
    }
}
