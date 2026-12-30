package com.example.auth_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank(message = "Full name is required")
    @Size(max=100)
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Email should be valid")
    @Pattern(
    regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+\\.[A-Za-z]{2,}$",
    message = "Email must have a valid domain, e.g. rahul@gmail.com"
    )
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8,max=72, message = "Password must contain 8 to 72 characters")
    private String password;
}
