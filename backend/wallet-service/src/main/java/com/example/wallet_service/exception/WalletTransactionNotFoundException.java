package com.example.wallet_service.exception;

public class WalletTransactionNotFoundException extends RuntimeException {

    public WalletTransactionNotFoundException(String message) {
        super(message);
    }
}
