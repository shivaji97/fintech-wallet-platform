package com.example.auth_service.dto;

import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;


@Setter
@Getter
public class UserProfileResponse {
    private Long id;
    private String fullName;
    private String email;
    private String role;
    private boolean enabled;
    private LocalDate createdAt;

    public UserProfileResponse(
            Long id,
            String fullName,
            String email,
            String role,
            boolean enabled,
            LocalDate createdAt) {

        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.enabled = enabled;
        this.createdAt = createdAt;
    }
}
