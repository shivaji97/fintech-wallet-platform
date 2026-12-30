package com.example.wallet_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.wallet_service.entities.Transaction;

public interface TransactionRepository extends JpaRepository<Transaction,Long> {

    boolean existsByIdempotencyKey(String idempotencyKey);

}
