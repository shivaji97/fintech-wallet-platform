package com.example.wallet_service.controller;

import java.time.Instant;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.wallet_service.dto.DepositRequest;
import com.example.wallet_service.dto.DepositResponse;
import com.example.wallet_service.dto.PageResponse;
import com.example.wallet_service.dto.TransactionHistoryResponse;
import com.example.wallet_service.dto.TransferRequest;
import com.example.wallet_service.dto.TransferResponse;
import com.example.wallet_service.dto.WalletBalanceResponse;
import com.example.wallet_service.dto.WalletDashboardResponse;
import com.example.wallet_service.dto.WalletRequest;
import com.example.wallet_service.dto.WalletResponse;
import com.example.wallet_service.dto.WithdrawalRequest;
import com.example.wallet_service.enums.TransactionType;
import com.example.wallet_service.service.WalletService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/wallet")
@RequiredArgsConstructor
public class WalletController {
    private final WalletService walletService;


    @PostMapping("/create")
    public ResponseEntity<WalletResponse> createWallet(@Valid @RequestBody WalletRequest WalletRequest,Authentication authentication) {
         // The wallet security filter will set the authenticated
        // principal to the user's ID.
        Long userId = (Long) authentication.getPrincipal();

        WalletResponse response =
            walletService.createWallet(userId, WalletRequest);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(response);
    }

    @GetMapping("/me")
public ResponseEntity<WalletResponse> getCurrentWalletDetails(
        Authentication authentication) {

    Long userId = (Long) authentication.getPrincipal();

    WalletResponse response =
            walletService.getWalletDetails(userId);

    return ResponseEntity.ok(response);
}

@GetMapping("/me/balance")
public ResponseEntity<WalletBalanceResponse> getWalletBalance(
        Authentication authentication) {

    Long userId = (Long) authentication.getPrincipal();

    WalletBalanceResponse response =
            walletService.getWalletBalance(userId);

    return ResponseEntity.ok(response);
}

    @PostMapping("/transfer")
public ResponseEntity<TransferResponse> transferMoney(
        @Valid @RequestBody TransferRequest request,
        Authentication authentication) {

    Long senderUserId = (Long) authentication.getPrincipal();

    TransferResponse response =
        walletService.transferMoney(senderUserId, request);

    return ResponseEntity.ok(response);
}

@GetMapping("/transactions")
public ResponseEntity<PageResponse<TransactionHistoryResponse>>
        getTransactionHistory(

        Authentication authentication,

        @RequestParam(defaultValue = "0")
        int page,

        @RequestParam(defaultValue = "10")
        int size,

        @RequestParam(required = false)
        TransactionType type,

        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        Instant from,

        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        Instant to) {

    Long userId = (Long) authentication.getPrincipal();

    PageResponse<TransactionHistoryResponse> response =
        walletService.getTransactionHistory(
            userId,
            type,
            from,
            to,
            page,
            size
        );

    return ResponseEntity.ok(response);
}

@GetMapping("/transactions/{reference}")
public ResponseEntity<TransactionHistoryResponse>
        getTransactionByReference(

        @PathVariable("reference") String reference,

        Authentication authentication) {

    Long userId = (Long) authentication.getPrincipal();

    TransactionHistoryResponse response =
        walletService.getTransactionByReference(
            userId,
            reference
        );

    return ResponseEntity.ok(response);
}

@GetMapping("/dashboard")
public ResponseEntity<WalletDashboardResponse> getWalletDashboard(
        @RequestParam(defaultValue = "6") int months,
        Authentication authentication) {

    Long userId = (Long) authentication.getPrincipal();

    WalletDashboardResponse response =
        walletService.getWalletDashboard(userId, months);

    return ResponseEntity.ok(response);
}

    @GetMapping("/balance/{userId}")
    public ResponseEntity<?> getBalance(@PathVariable Long userId) {
        return ResponseEntity.ok(walletService.getBalance(userId));
    }

    @PostMapping("/deposit")
public ResponseEntity<DepositResponse> depositMoney(
        @Valid @RequestBody DepositRequest request,
        Authentication authentication) {

    Long userId = (Long) authentication.getPrincipal();

    DepositResponse response =
            walletService.depositMoney(userId, request);

    return ResponseEntity.ok(response);
}


@PostMapping("/withdraw")
public ResponseEntity<DepositResponse> withdrawMoney(
        @Valid @RequestBody WithdrawalRequest request,
        Authentication authentication) {

    Long userId = (Long) authentication.getPrincipal();

    DepositResponse response =
            walletService.withdrawMoney(userId, request);

    return ResponseEntity.ok(response);
}



}
