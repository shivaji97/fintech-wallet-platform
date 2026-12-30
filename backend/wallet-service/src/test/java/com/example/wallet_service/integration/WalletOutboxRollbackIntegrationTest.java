package com.example.wallet_service.integration;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.example.wallet_service.dto.WalletRequest;
import com.example.wallet_service.entities.OutboxEvent;
import com.example.wallet_service.repository.OutboxEventRepository;
import com.example.wallet_service.repository.WalletRepository;
import com.example.wallet_service.service.WalletService;

@SpringBootTest
class WalletOutboxRollbackIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    @MockitoBean
    private OutboxEventRepository outboxEventRepository;

    @Test
    void createWallet_shouldRollbackWallet_whenOutboxPersistenceFails() {

        // Arrange
        Long userId = 987654321L;

        WalletRequest request = WalletRequest.builder()
                .currency("INR")
                .build();

        // Simulate a database failure while saving the outbox event.
        doThrow(new DataIntegrityViolationException(
                "Simulated outbox database failure"
        )).when(outboxEventRepository).save(any(OutboxEvent.class));

        // Act + Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> walletService.createWallet(userId, request)
        );

        // The wallet must not have been committed.
        Optional<?> savedWallet = walletRepository.findByUserId(userId);

        assertTrue(
                savedWallet.isEmpty(),
                "Wallet must be rolled back when outbox persistence fails"
        );
    }
}
