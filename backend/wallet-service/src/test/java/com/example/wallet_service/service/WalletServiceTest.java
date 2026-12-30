package com.example.wallet_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.example.wallet_service.dto.DepositRequest;
import com.example.wallet_service.dto.DepositResponse;
import com.example.wallet_service.dto.NotificationEvent;
import com.example.wallet_service.dto.PageResponse;
import com.example.wallet_service.dto.TransactionHistoryResponse;
import com.example.wallet_service.dto.TransferRequest;
import com.example.wallet_service.dto.TransferResponse;
import com.example.wallet_service.dto.WalletDashboardResponse;
import com.example.wallet_service.dto.WalletRequest;
import com.example.wallet_service.dto.WalletResponse;
import com.example.wallet_service.dto.WithdrawalRequest;
import com.example.wallet_service.entities.Wallet;
import com.example.wallet_service.entities.WalletTransaction;
import com.example.wallet_service.enums.TransactionStatus;
import com.example.wallet_service.enums.TransactionType;
import com.example.wallet_service.enums.WalletStatus;
import com.example.wallet_service.exception.InsufficientBalanceException;
import com.example.wallet_service.exception.WalletAlreadyExistsException;
import com.example.wallet_service.exception.WalletNotActiveException;
import com.example.wallet_service.exception.WalletNotFoundException;
import com.example.wallet_service.exception.WalletTransactionNotFoundException;
import com.example.wallet_service.repository.TransactionRepository;
import com.example.wallet_service.repository.WalletRepository;
import com.example.wallet_service.repository.WalletTransactionRepository;
import com.example.wallet_service.service.OutboxService;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private WalletTransactionRepository walletTransactionRepository;

    @Mock
private TransactionRepository transactionRepository;

@Mock
private OutboxService outboxService;

    private WalletService walletService;

    private Wallet senderWallet;
    private Wallet receiverWallet;

    @BeforeEach
    void setUp() {

        MockitoAnnotations.openMocks(this);

    walletService = new WalletService(
        walletRepository,
        outboxService,
        walletTransactionRepository
    );

        senderWallet = createWallet(1L, 101L, "WALLET-SENDER", "5000.00");

        receiverWallet = createWallet(2L, 202L, "WALLET-RECEIVER", "1000.00");
    }

    // --------------------------------------------------
    // Helper method
    // --------------------------------------------------

    private Wallet createWallet(
            Long walletId,
            Long userId,
            String walletNumber,
            String balance) {

        return Wallet.builder()
            .id(walletId)
            .userId(userId)
            .walletNumber(walletNumber)
            .balance(new BigDecimal(balance))
            .currency("INR")
            .status(WalletStatus.ACTIVE)
            .createdAt(Instant.now())
            .build();
    }

    // ==================================================
    // TEST 1: CREATE WALLET
    // ==================================================

    @Test
    void createWallet_ShouldCreateWalletSuccessfully() {

        WalletRequest request = new WalletRequest("INR");

        when(walletRepository.existsByUserId(101L))
            .thenReturn(false);

        when(walletRepository.save(any(Wallet.class)))
        .thenAnswer(invocation -> {
            Wallet wallet = invocation.getArgument(0);

            ReflectionTestUtils.setField(wallet, "id", 1L);

            return wallet;
        });

        WalletResponse response =
            walletService.createWallet(101L, request);

        assertNotNull(response);

        assertEquals(101L, response.getUserId());

        assertEquals(BigDecimal.ZERO, response.getBalance());

        assertEquals("INR", response.getCurrency());

        assertEquals(WalletStatus.ACTIVE, response.getStatus());

        assertNotNull(response.getWalletNumber());
        verify(outboxService).saveEvent(
        any(NotificationEvent.class),
        eq("wallet.created")
);

        verify(walletRepository).save(any(Wallet.class));
    }

    @Test
    void createWallet_ShouldThrowExceptionWhenWalletAlreadyExists() {

        WalletRequest request = new WalletRequest();
        request.setCurrency("INR");

        when(walletRepository.existsByUserId(101L))
            .thenReturn(true);

        assertThrows(
            WalletAlreadyExistsException.class,
            () -> walletService.createWallet(101L, request)
        );

        verify(walletRepository, never()).save(any(Wallet.class));
    }

    // ==================================================
    // TEST 2: DEPOSIT MONEY
    // ==================================================

    @Test
    void depositMoney_ShouldIncreaseBalanceSuccessfully() {

        DepositRequest request = new DepositRequest();
        request.setAmount(new BigDecimal("1000.00"));
        request.setDescription("Test deposit");

        when(walletRepository.findByUserIdForUpdate(101L))
            .thenReturn(Optional.of(senderWallet));

        when(walletRepository.saveAndFlush(any(Wallet.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        when(walletTransactionRepository.save(any(WalletTransaction.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        DepositResponse response =
            walletService.depositMoney(101L, request);

        assertNotNull(response);

        assertEquals(
            0,
            new BigDecimal("6000.00")
                .compareTo(senderWallet.getBalance())
        );

        assertEquals(
            TransactionType.DEPOSIT,
            response.getTransactionType()
        );

        assertEquals(
            0,
            new BigDecimal("1000.00").compareTo(response.getAmount())
        );

        verify(walletRepository).saveAndFlush(senderWallet);
        verify(outboxService).saveEvent(
        any(NotificationEvent.class),
        eq("wallet.deposit.success")
);

        verify(walletTransactionRepository).save(any(WalletTransaction.class));
    }

    @Test
    void depositMoney_ShouldThrowExceptionWhenWalletNotFound() {

        DepositRequest request = new DepositRequest();
        request.setAmount(new BigDecimal("1000.00"));

        when(walletRepository.findByUserIdForUpdate(101L))
            .thenReturn(Optional.empty());

        assertThrows(
            WalletNotFoundException.class,
            () -> walletService.depositMoney(101L, request)
        );

        verify(walletTransactionRepository, never())
            .save(any(WalletTransaction.class));
    }

    @Test
    void depositMoney_ShouldRejectBlockedWallet() {

        senderWallet.setStatus(WalletStatus.BLOCKED);

        DepositRequest request = new DepositRequest();
        request.setAmount(new BigDecimal("1000.00"));

        when(walletRepository.findByUserIdForUpdate(101L))
            .thenReturn(Optional.of(senderWallet));

        assertThrows(
            WalletNotActiveException.class,
            () -> walletService.depositMoney(101L, request)
        );

        verify(walletRepository, never()).saveAndFlush(any(Wallet.class));
    }

    // ==================================================
    // TEST 3: WITHDRAW MONEY
    // ==================================================

    @Test
    void withdrawMoney_ShouldDeductBalanceSuccessfully() {

        WithdrawalRequest request = new WithdrawalRequest();
        request.setAmount(new BigDecimal("1000.00"));
        request.setDescription("Test withdrawal");

        when(walletRepository.findByUserIdForUpdate(101L))
            .thenReturn(Optional.of(senderWallet));

        when(walletRepository.saveAndFlush(any(Wallet.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        when(walletTransactionRepository.save(any(WalletTransaction.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        DepositResponse response =
            walletService.withdrawMoney(101L, request);

        assertNotNull(response);

        assertEquals(
            0,
            new BigDecimal("4000.00")
                .compareTo(senderWallet.getBalance())
        );

        assertEquals(
            TransactionType.WITHDRAWAL,
            response.getTransactionType()
        );

        verify(walletRepository).saveAndFlush(senderWallet);
        verify(outboxService).saveEvent(
        any(NotificationEvent.class),
        eq("wallet.withdrawal.success")
);
        verify(walletTransactionRepository).save(any(WalletTransaction.class));
    }

    @Test
    void withdrawMoney_ShouldThrowInsufficientBalanceException() {

        WithdrawalRequest request = new WithdrawalRequest();
        request.setAmount(new BigDecimal("6000.00"));

        when(walletRepository.findByUserIdForUpdate(101L))
            .thenReturn(Optional.of(senderWallet));

        assertThrows(
            InsufficientBalanceException.class,
            () -> walletService.withdrawMoney(101L, request)
        );

        // Balance must remain unchanged
        assertEquals(
            0,
            new BigDecimal("5000.00")
                .compareTo(senderWallet.getBalance())
        );

        verify(walletRepository, never()).saveAndFlush(any(Wallet.class));

        verify(walletTransactionRepository, never())
            .save(any(WalletTransaction.class));
    }

    @Test
    void withdrawMoney_ShouldRejectZeroAmount() {

        WithdrawalRequest request = new WithdrawalRequest();
        request.setAmount(BigDecimal.ZERO);

        when(walletRepository.findByUserIdForUpdate(101L))
            .thenReturn(Optional.of(senderWallet));

        assertThrows(
            IllegalArgumentException.class,
            () -> walletService.withdrawMoney(101L, request)
        );
    }

    // ==================================================
    // TEST 4: WALLET-TO-WALLET TRANSFER
    // ==================================================

    @Test
    void transferMoney_ShouldTransferSuccessfully() {

        TransferRequest request = new TransferRequest();
        request.setReceiverWalletNumber("WALLET-RECEIVER");
        request.setAmount(new BigDecimal("1500.00"));
        request.setDescription("Test transfer");

        when(walletRepository.findWalletIdByUserId(101L))
            .thenReturn(Optional.of(1L));

        when(walletRepository.findWalletIdByWalletNumber("WALLET-RECEIVER"))
            .thenReturn(Optional.of(2L));

        when(walletRepository.findWalletsForUpdate(anyList()))
            .thenReturn(List.of(senderWallet, receiverWallet));

        when(walletRepository.saveAllAndFlush(anyList()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        when(walletTransactionRepository.saveAllAndFlush(anyList()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        TransferResponse response =
            walletService.transferMoney(101L, request);

        assertNotNull(response);

        assertEquals(
            0,
            new BigDecimal("3500.00")
                .compareTo(senderWallet.getBalance())
        );

        assertEquals(
            0,
            new BigDecimal("2500.00")
                .compareTo(receiverWallet.getBalance())
        );

        assertEquals(
            0,
            new BigDecimal("1500.00").compareTo(response.getAmount())
        );

        assertEquals(TransactionStatus.SUCCESS, response.getStatus());

        assertNotNull(response.getTransferReference());

        verify(walletRepository).findWalletsForUpdate(anyList());
        verify(outboxService, times(2)).saveEvent(
        any(NotificationEvent.class),
        anyString()
);

        verify(walletRepository).saveAllAndFlush(anyList());

        verify(walletTransactionRepository).saveAllAndFlush(anyList());
    }

    @Test
    void transferMoney_ShouldRejectSelfTransfer() {

        TransferRequest request = new TransferRequest();
        request.setReceiverWalletNumber("WALLET-SENDER");
        request.setAmount(new BigDecimal("100.00"));

        when(walletRepository.findWalletIdByUserId(101L))
            .thenReturn(Optional.of(1L));

        when(walletRepository.findWalletIdByWalletNumber("WALLET-SENDER"))
            .thenReturn(Optional.of(1L));

        assertThrows(
            IllegalArgumentException.class,
            () -> walletService.transferMoney(101L, request)
        );

        verify(walletRepository, never()).findWalletsForUpdate(anyList());
    }

    @Test
    void transferMoney_ShouldRejectInsufficientBalance() {

        TransferRequest request = new TransferRequest();
        request.setReceiverWalletNumber("WALLET-RECEIVER");
        request.setAmount(new BigDecimal("6000.00"));

        when(walletRepository.findWalletIdByUserId(101L))
            .thenReturn(Optional.of(1L));

        when(walletRepository.findWalletIdByWalletNumber("WALLET-RECEIVER"))
            .thenReturn(Optional.of(2L));

        when(walletRepository.findWalletsForUpdate(anyList()))
            .thenReturn(List.of(senderWallet, receiverWallet));

        assertThrows(
            InsufficientBalanceException.class,
            () -> walletService.transferMoney(101L, request)
        );

        assertEquals(
            0,
            new BigDecimal("5000.00").compareTo(senderWallet.getBalance())
        );

        assertEquals(
            0,
            new BigDecimal("1000.00").compareTo(receiverWallet.getBalance())
        );

        verify(walletRepository, never()).saveAllAndFlush(anyList());

        verify(walletTransactionRepository, never())
            .saveAllAndFlush(anyList());
    }

    @Test
    void transferMoney_ShouldRejectDifferentCurrencies() {

        receiverWallet.setCurrency("USD");

        TransferRequest request = new TransferRequest();
        request.setReceiverWalletNumber("WALLET-RECEIVER");
        request.setAmount(new BigDecimal("100.00"));

        when(walletRepository.findWalletIdByUserId(101L))
            .thenReturn(Optional.of(1L));

        when(walletRepository.findWalletIdByWalletNumber("WALLET-RECEIVER"))
            .thenReturn(Optional.of(2L));

        when(walletRepository.findWalletsForUpdate(anyList()))
            .thenReturn(List.of(senderWallet, receiverWallet));

        assertThrows(
            IllegalArgumentException.class,
            () -> walletService.transferMoney(101L, request)
        );

        verify(walletRepository, never()).saveAllAndFlush(anyList());
    }

    // ==================================================
    // TEST 5: TRANSACTION HISTORY
    // ==================================================

    @Test
void getTransactionHistory_ShouldReturnPaginatedTransactions() {

    Long userId = 1L;

    Page<WalletTransaction> transactionPage =
            new PageImpl<>(
                    List.of(),
                    PageRequest.of(0, 10),
                    0
            );

    when(walletRepository.existsByUserId(userId))
            .thenReturn(true);

    when(walletTransactionRepository.findAll(
            ArgumentMatchers.<Specification<WalletTransaction>>any(),
            any(Pageable.class)
    )).thenReturn(transactionPage);

    PageResponse<TransactionHistoryResponse> response =
            walletService.getTransactionHistory(
                    userId,
                    null,
                    null,
                    null,
                    0,
                    10
            );

    assertNotNull(response);
    assertEquals(0, response.getTotalElements());
    assertEquals(0, response.getContent().size());
    assertEquals(0, response.getPage());
    assertEquals(10, response.getSize());

    verify(walletRepository).existsByUserId(userId);
}
    @Test
    void getTransactionHistory_ShouldRejectInvalidPageSize() {

        assertThrows(
            IllegalArgumentException.class,
            () -> walletService.getTransactionHistory(
                101L,
                null,
                null,
                null,
                0,
                101
            )
        );

        verify(walletTransactionRepository, never())
            .findTransactionHistory(anyLong(), any(), any(), any(), any());
    }

    // ==================================================
    // TEST 6: TRANSACTION DETAILS
    // ==================================================

    @Test
    void getTransactionByReference_ShouldReturnTransaction() {

        WalletTransaction transaction = WalletTransaction.builder()
            .Id(10L)
            .wallet(senderWallet)
            .transactionReference("TXN-TEST-001")
            .transactionType(TransactionType.DEPOSIT)
            .amount(new BigDecimal("1000.00"))
            .balanceAfter(new BigDecimal("6000.00"))
            .currency("INR")
            .status(TransactionStatus.SUCCESS)
            .createdAt(Instant.now())
            .build();

        when(walletTransactionRepository
            .findByTransactionReferenceAndWallet_UserId(
                "TXN-TEST-001",
                101L
            ))
            .thenReturn(Optional.of(transaction));

        TransactionHistoryResponse response =
            walletService.getTransactionByReference(
                101L,
                "TXN-TEST-001"
            );

        assertNotNull(response);

        assertEquals(
            "TXN-TEST-001",
            response.getTransactionReference()
        );
    }

    @Test
    void getTransactionByReference_ShouldRejectUnknownReference() {

        when(walletTransactionRepository
            .findByTransactionReferenceAndWallet_UserId(
                "INVALID-REF",
                101L
            ))
            .thenReturn(Optional.empty());

        assertThrows(
            WalletTransactionNotFoundException.class,
            () -> walletService.getTransactionByReference(
                101L,
                "INVALID-REF"
            )
        );
    }

    // ==================================================
// TEST 7: DASHBOARD
// ==================================================

@Test
void getWalletDashboard_ShouldReturnDashboardSuccessfully() {

    WalletTransactionRepository.DashboardTotalsProjection totals =
        mock(WalletTransactionRepository.DashboardTotalsProjection.class);

    when(totals.getTotalDeposits())
        .thenReturn(new BigDecimal("5000.00"));

    when(totals.getTotalWithdrawals())
        .thenReturn(new BigDecimal("500.00"));

    when(totals.getTotalTransfers())
        .thenReturn(new BigDecimal("1500.00"));

    when(totals.getDepositCount()).thenReturn(2L);

    when(totals.getWithdrawalCount()).thenReturn(1L);

    when(totals.getTransferCount()).thenReturn(1L);

    when(walletRepository.findByUserId(101L))
        .thenReturn(Optional.of(senderWallet));

    when(walletTransactionRepository.getDashboardTotals(1L))
        .thenReturn(totals);

    when(walletTransactionRepository.getMonthlyTransactionSummary(
        eq(1L), any(Instant.class), any(Instant.class)
    )).thenReturn(List.of());

    WalletDashboardResponse response =
        walletService.getWalletDashboard(101L, 6);

    assertNotNull(response);

    assertEquals(1L, response.getWalletId());

    assertEquals(
        0,
        new BigDecimal("5000.00")
            .compareTo(response.getTotalDeposits())
    );

    assertEquals(
        0,
        new BigDecimal("500.00")
            .compareTo(response.getTotalWithdrawals())
    );

    assertEquals(
        0,
        new BigDecimal("1500.00")
            .compareTo(response.getTotalTransfers())
    );

    assertEquals(2L, response.getTotalDepositTransactions());

    assertEquals(1L, response.getTotalWithdrawalTransactions());

    assertEquals(1L, response.getTotalTransfersCount());

    // Six months should be returned, even when all are empty.
    assertEquals(6, response.getMonthlySummaries().size());

    assertNotNull(response.getGeneratedAt());
}

@Test
void getWalletDashboard_ShouldRejectInvalidMonthRange() {

    assertThrows(
        IllegalArgumentException.class,
        () -> walletService.getWalletDashboard(101L, 0)
    );

    assertThrows(
        IllegalArgumentException.class,
        () -> walletService.getWalletDashboard(101L, 25)
    );

    verify(walletRepository, never()).findByUserId(anyLong());
}

@Test
void getWalletDashboard_ShouldThrowExceptionWhenWalletNotFound() {

    when(walletRepository.findByUserId(101L))
        .thenReturn(Optional.empty());

    assertThrows(
        WalletNotFoundException.class,
        () -> walletService.getWalletDashboard(101L, 6)
    );

    verify(walletTransactionRepository, never())
        .getDashboardTotals(anyLong());
}

@Test
void transferMoney_ShouldCreateTwoTransactionsWithSameTransferReference() {

    TransferRequest request = new TransferRequest();
    request.setReceiverWalletNumber("WALLET-RECEIVER");
    request.setAmount(new BigDecimal("500.00"));

    when(walletRepository.findWalletIdByUserId(101L))
        .thenReturn(Optional.of(1L));

    when(walletRepository.findWalletIdByWalletNumber("WALLET-RECEIVER"))
        .thenReturn(Optional.of(2L));

    when(walletRepository.findWalletsForUpdate(anyList()))
        .thenReturn(List.of(senderWallet, receiverWallet));

    when(walletRepository.saveAllAndFlush(anyList()))
        .thenAnswer(invocation -> invocation.getArgument(0));

    when(walletTransactionRepository.saveAllAndFlush(anyList()))
        .thenAnswer(invocation -> invocation.getArgument(0));

    TransferResponse response =
        walletService.transferMoney(101L, request);

    @SuppressWarnings("unchecked")
    org.mockito.ArgumentCaptor<List<WalletTransaction>> captor =
        org.mockito.ArgumentCaptor.forClass(List.class);

    verify(walletTransactionRepository)
        .saveAllAndFlush(captor.capture());

    List<WalletTransaction> transactions = captor.getValue();

    assertEquals(2, transactions.size());

    WalletTransaction debit = transactions.get(0);
    WalletTransaction credit = transactions.get(1);

    assertEquals(
        TransactionType.WITHDRAWAL,
        debit.getTransactionType()
    );

    assertEquals(
        TransactionType.DEPOSIT,
        credit.getTransactionType()
    );

    assertEquals(
        response.getTransferReference(),
        debit.getTransferReference()
    );

    assertEquals(
        response.getTransferReference(),
        credit.getTransferReference()
    );

    assertNotEquals(
        debit.getTransactionReference(),
        credit.getTransactionReference()
    );
}
}
