package com.example.wallet_service.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TransferRequest {
    @NotBlank(message = "Receiver wallet number is required")
    @Size(max = 30, message = "Wallet number cannot exceed 30 characters")
    private String receiverWalletNumber;

    @NotNull(message = "Transfer amount is required")
    @DecimalMin(
        value = "0.01",
        message = "Transfer amount must be greater than zero"
    )
    @Digits(
        integer = 17,
        fraction = 2,
        message = "Amount can have maximum 17 integer digits and 2 decimal places"
    )
    private BigDecimal amount;

    @Size(max = 255, message = "Description cannot exceed 255 characters")
    private String description;
}
