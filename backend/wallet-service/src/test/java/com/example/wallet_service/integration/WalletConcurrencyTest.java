package com.example.wallet_service.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.TimeZone;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.example.wallet_service.dto.WithdrawalRequest;
import com.example.wallet_service.entities.Wallet;
import com.example.wallet_service.enums.WalletStatus;
import com.example.wallet_service.exception.InsufficientBalanceException;
import com.example.wallet_service.repository.WalletRepository;
import com.example.wallet_service.repository.WalletTransactionRepository;
import com.example.wallet_service.service.OutboxService;
import com.example.wallet_service.service.WalletService;

@DataJpaTest
@Testcontainers
@Import(WalletService.class)
@AutoConfigureTestDatabase(
    replace = AutoConfigureTestDatabase.Replace.NONE
)
class WalletConcurrencyTest {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }
    @Container
    static final PostgreSQLContainer<?> postgres =
        new PostgreSQLContainer<>("postgres:17.6")
            .withDatabaseName("wallet_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {

        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add(
    "spring.jpa.properties.hibernate.jdbc.time_zone",
    () -> "UTC"
);
    }

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletTransactionRepository transactionRepository;

    @MockitoBean
    private OutboxService outboxService;

    private Long userId;

    @BeforeEach
    void setUp() {

        transactionRepository.deleteAll();
        walletRepository.deleteAll();

        userId = 101L;

        Wallet wallet = Wallet.builder()
            .userId(userId)
            .walletNumber("WALLET-CONCURRENT-TEST")
            .balance(new BigDecimal("1000.00"))
            .currency("INR")
            .status(WalletStatus.ACTIVE)
            .build();

        walletRepository.saveAndFlush(wallet);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentWithdrawals_ShouldPreventNegativeBalance()
            throws Exception {

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {

            Future<Boolean> firstRequest = executor.submit(() -> {
                ready.countDown();
                start.await();
                return performWithdrawal();
            });

            Future<Boolean> secondRequest = executor.submit(() -> {
                ready.countDown();
                start.await();
                return performWithdrawal();
            });

            assertTrue(ready.await(10, TimeUnit.SECONDS));

            start.countDown();

            boolean firstSuccess =
                firstRequest.get(30, TimeUnit.SECONDS);

            boolean secondSuccess =
                secondRequest.get(30, TimeUnit.SECONDS);

            // Exactly one withdrawal should succeed.
            assertNotEquals(firstSuccess, secondSuccess);

            Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow();

            assertEquals(
                0,
                new BigDecimal("300.00").compareTo(wallet.getBalance())
            );

            assertEquals(1, transactionRepository.count());

        } finally {
            executor.shutdownNow();
        }
    }

    private boolean performWithdrawal() {

        WithdrawalRequest request = new WithdrawalRequest();

        request.setAmount(new BigDecimal("700.00"));
        request.setDescription("Concurrent withdrawal test");

        try {

            walletService.withdrawMoney(userId, request);

            return true;

        } catch (InsufficientBalanceException exception) {

            return false;
        }
    }
}
