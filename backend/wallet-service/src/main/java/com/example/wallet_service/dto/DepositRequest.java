package com.example.wallet_service.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DepositRequest {
    @NotNull(message = "Deposit amount is required")
    @DecimalMin(
        value = "0.01",
        message = "Deposit amount must be greater than zero"
    )
    @Digits(
        integer = 17,
        fraction = 2,
        message = "Amount can have maximum 17 integer digits and 2 decimal places"
    )
    private BigDecimal amount;

    @Size(
        max = 255,
        message = "Description cannot exceed 255 characters"
    )
    private String description;
}
