package com.example.wallet_service.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.wallet_service.dto.BalanceResponse;
import com.example.wallet_service.dto.TransferRequest;
import com.example.wallet_service.dto.TransferResponse;
import com.example.wallet_service.dto.WalletBalanceResponse;
import com.example.wallet_service.dto.WalletDashboardResponse;
import com.example.wallet_service.entities.Wallet;
import com.example.wallet_service.exception.InsufficientBalanceException;
import com.example.wallet_service.exception.WalletAlreadyExistsException;
import com.example.wallet_service.exception.WalletNotFoundException;
import com.example.wallet_service.exception.WalletTransactionNotFoundException;
import com.example.wallet_service.repository.WalletRepository;
import com.example.wallet_service.repository.WalletTransactionRepository;
import com.example.wallet_service.repository.WalletTransactionRepository.DashboardTotalsProjection;
import com.example.wallet_service.repository.WalletTransactionRepository.MonthlySummaryProjection;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.PageRequest;

import com.example.wallet_service.dto.DepositRequest;
import com.example.wallet_service.dto.DepositResponse;
import com.example.wallet_service.dto.MonthlyTransactionSummary;
import com.example.wallet_service.dto.PageResponse;
import com.example.wallet_service.dto.TransactionHistoryResponse;
import com.example.wallet_service.dto.WalletRequest;
import com.example.wallet_service.dto.WalletResponse;
import com.example.wallet_service.dto.WithdrawalRequest;
import com.example.wallet_service.dto.NotificationEvent;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.example.wallet_service.entities.WalletTransaction;
import com.example.wallet_service.enums.TransactionStatus;
import com.example.wallet_service.enums.TransactionType;
import com.example.wallet_service.enums.WalletStatus;
import com.example.wallet_service.exception.WalletNotActiveException;
import org.springframework.transaction.annotation.Propagation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class WalletService {

    private final WalletRepository walletRepository;
    private final OutboxService outboxService;
    private final WalletTransactionRepository walletTransactionRepository;

    @Transactional
    public WalletResponse createWallet(Long userId, WalletRequest walletRequest) {

        if (walletRepository.existsByUserId(userId)) {
            throw new WalletAlreadyExistsException("Wallet already exists for user ID: " + userId);
        }

        String walletNumber = generateWalletNumber();

        Wallet wallet = Wallet.builder()
                .userId(userId)
                .walletNumber(walletNumber)
                .balance(BigDecimal.ZERO)
                .currency(walletRequest.getCurrency())
                .status(WalletStatus.ACTIVE)
                .build();

        Wallet savedWallet = walletRepository.save(wallet);

    saveNotificationEvent(
        "WALLET_CREATED",
        savedWallet.getUserId(),
        savedWallet.getId(),
        null,
        null,
        null,
        BigDecimal.ZERO,
        savedWallet.getBalance(),
        savedWallet.getCurrency(),
        "Wallet created successfully",
        "wallet.created"
);

        return WalletResponse.builder()
                .walletId(savedWallet.getId())
                .userId(savedWallet.getUserId())
                .walletNumber(savedWallet.getWalletNumber())
                .balance(savedWallet.getBalance())
                .currency(savedWallet.getCurrency())
                .status(savedWallet.getStatus())
                .createdAt(savedWallet.getCreatedAt())
                .build();
}

private String generateWalletNumber() {
    return "WALLET" +
    UUID.randomUUID().toString().
    replace("-", "")
    .substring(0, 20)
    .toUpperCase();
    }

    public BalanceResponse getBalance(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("Wallet not found for user: " + userId));
        return new BalanceResponse(wallet.getBalance());
    }

    private String generateTransferReference() {
    return "TRF-" + UUID.randomUUID()
        .toString()
        .replace("-", "")
        .toUpperCase();
}


private void saveNotificationEvent(
        String eventType,
        Long userId,
        Long walletId,
        String transactionReference,
        String transferReference,
        String transactionType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String currency,
        String description,
        String routingKey) {

            if (userId == null || userId <= 0) {
        throw new IllegalArgumentException(
                "User ID must be positive"
        );
    }

    if (walletId == null || walletId <= 0) {
        throw new IllegalArgumentException(
                "Wallet ID must be positive"
        );
    }
    NotificationEvent event = NotificationEvent.builder()
            .eventType(eventType)
            .userId(userId)
            .walletId(walletId)
            .transactionReference(transactionReference)
            .transferReference(transferReference)
            .transactionType(transactionType)
            .amount(amount)
            .balanceAfter(balanceAfter)
            .currency(currency)
            .description(description)
            .occurredAt(Instant.now())
            .build();

    outboxService.saveEvent(event, routingKey);
}


@Transactional(readOnly = true)
public PageResponse<TransactionHistoryResponse> getTransactionHistory(
        Long userId,
        TransactionType type,
        Instant fromDate,
        Instant toDate,
        int page,
        int size) {

    // 1. Validate pagination
    if (page < 0) {
        throw new IllegalArgumentException(
                "Page number cannot be negative");
    }

    if (size < 1 || size > 100) {
        throw new IllegalArgumentException(
                "Page size must be between 1 and 100");
    }

    // 2. Validate date range
    if (fromDate != null && toDate != null
            && !fromDate.isBefore(toDate)) {
        throw new IllegalArgumentException(
                "From date must be earlier than to date");
    }

    // 3. Check user's wallet
    if (!walletRepository.existsByUserId(userId)) {
        throw new WalletNotFoundException(
                "Wallet not found for user ID: " + userId);
    }

    // 4. Create dynamic transaction filters
    Specification<WalletTransaction> specification =
            (root, query, cb) -> {

        List<Predicate> predicates = new ArrayList<>();

        // Authenticated user's transactions only
        predicates.add(
                cb.equal(
                        root.join("wallet").get("userId"),
                        userId
                )
        );

        // Transaction type filter
        if (type != null) {

            if (type == TransactionType.TRANSFER) {

                predicates.add(
                        cb.isNotNull(
                                root.get("transferReference")
                        )
                );

            } else {

                predicates.add(
                        cb.equal(
                                root.get("transactionType"),
                                type
                        )
                );
            }
        }

        // Start date filter
        if (fromDate != null) {
            predicates.add(
                    cb.greaterThanOrEqualTo(
                            root.get("createdAt"),
                            fromDate
                    )
            );
        }

        // End date filter (exclusive)
        if (toDate != null) {
            predicates.add(
                    cb.lessThan(
                            root.get("createdAt"),
                            toDate
                    )
            );
        }

        return cb.and(
                predicates.toArray(new Predicate[0])
        );
    };

    // 5. Pagination and sorting
    Pageable pageable = PageRequest.of(
            page,
            size,
            Sort.by(
                    Sort.Order.desc("createdAt"),
                    Sort.Order.desc("id")
            )
    );

    // 6. Fetch transactions
    Page<WalletTransaction> transactionPage =
            walletTransactionRepository.findAll(
                    specification,
                    pageable
            );

    // 7. Convert entities into response DTOs
    List<TransactionHistoryResponse> transactions =
            transactionPage.getContent()
                    .stream()
                    .map(this::mapToTransactionHistoryResponse)
                    .toList();

    // 8. Return paginated response
    return PageResponse.<TransactionHistoryResponse>builder()
            .content(transactions)
            .page(transactionPage.getNumber())
            .size(transactionPage.getSize())
            .totalElements(transactionPage.getTotalElements())
            .totalPages(transactionPage.getTotalPages())
            .first(transactionPage.isFirst())
            .last(transactionPage.isLast())
            .empty(transactionPage.isEmpty())
            .build();
}

private TransactionHistoryResponse mapToTransactionHistoryResponse(
        WalletTransaction transaction) {

    return TransactionHistoryResponse.builder()
        .transactionId(transaction.getId())
        .transactionReference(
            transaction.getTransactionReference()
        )
        .transferReference(
            transaction.getTransferReference()
        )
        .walletId(transaction.getWallet().getId())
        .transactionType(transaction.getTransactionType())
        .amount(transaction.getAmount())
        .balanceAfter(transaction.getBalanceAfter())
        .currency(transaction.getCurrency())
        .status(transaction.getStatus())
        .description(transaction.getDescription())
        .createdAt(transaction.getCreatedAt())
        .build();
}

@Transactional(readOnly = true)
public WalletDashboardResponse getWalletDashboard(
        Long userId,
        int months) {

    // 1. Validate months
    if (months < 1 || months > 24) {
        throw new IllegalArgumentException(
            "Months must be between 1 and 24"
        );
    }

    // 2. Find user's wallet
    Wallet wallet = walletRepository.findByUserId(userId)
        .orElseThrow(() -> new WalletNotFoundException(
            "Wallet not found for user ID: " + userId
        ));

    // 3. Get all-time totals
    DashboardTotalsProjection totals =
        walletTransactionRepository.getDashboardTotals(wallet.getId());

    // 4. Calculate monthly date range in UTC
    YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);

    YearMonth firstMonth = currentMonth.minusMonths(months - 1L);

    Instant fromDate = firstMonth
        .atDay(1)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant();

    Instant toDate = currentMonth
        .plusMonths(1)
        .atDay(1)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant();

    // 5. Fetch monthly summaries from database
    List<MonthlySummaryProjection> monthlyData =
        walletTransactionRepository.getMonthlyTransactionSummary(
            wallet.getId(),
            fromDate,
            toDate
        );

    // 6. Index results by YearMonth
    Map<YearMonth, MonthlySummaryProjection> monthlyMap =
        new HashMap<>();

    for (MonthlySummaryProjection item : monthlyData) {

        YearMonth key = YearMonth.of(
            item.getYear(),
            item.getMonth()
        );

        monthlyMap.put(key, item);
    }

    // 7. Build all requested months, including empty months
    List<MonthlyTransactionSummary> monthlySummaries =
        new ArrayList<>();

    for (int i = 0; i < months; i++) {

        YearMonth month = firstMonth.plusMonths(i);

        MonthlySummaryProjection item = monthlyMap.get(month);

        BigDecimal deposits = item == null
            ? BigDecimal.ZERO
            : item.getDeposits();

        BigDecimal withdrawals = item == null
            ? BigDecimal.ZERO
            : item.getWithdrawals();

        BigDecimal transfers = item == null
            ? BigDecimal.ZERO
            : item.getTransfers();

        long depositCount = item == null
            ? 0L
            : item.getDepositCount();

        long withdrawalCount = item == null
            ? 0L
            : item.getWithdrawalCount();

        long transferCount = item == null
            ? 0L
            : item.getTransferCount();

        BigDecimal netCashFlow = deposits.subtract(withdrawals);

        monthlySummaries.add(
            MonthlyTransactionSummary.builder()
                .year(month.getYear())
                .month(month.getMonthValue())
                .monthName(
                    month.getMonth().getDisplayName(
                        TextStyle.FULL,
                        Locale.ENGLISH
                    )
                )
                .deposits(deposits)
                .withdrawals(withdrawals)
                .transfers(transfers)
                .depositCount(depositCount)
                .withdrawalCount(withdrawalCount)
                .transferCount(transferCount)
                .netCashFlow(netCashFlow)
                .build()
        );
    }

    // 8. Build dashboard response
    return WalletDashboardResponse.builder()
        .walletId(wallet.getId())
        .walletNumber(wallet.getWalletNumber())
        .currentBalance(wallet.getBalance())
        .currency(wallet.getCurrency())

        .totalDeposits(totals.getTotalDeposits())
        .totalWithdrawals(totals.getTotalWithdrawals())
        .totalTransfers(totals.getTotalTransfers())

        .totalDepositTransactions(
            totals.getDepositCount()
        )
        .totalWithdrawalTransactions(
            totals.getWithdrawalCount()
        )
        .totalTransfersCount(
            totals.getTransferCount()
        )

        .monthlySummaries(monthlySummaries)
        .generatedAt(Instant.now())
        .build();
}

@Transactional(readOnly = true)
public TransactionHistoryResponse getTransactionByReference(
        Long userId,
        String transactionReference) {

    WalletTransaction transaction =
        walletTransactionRepository
            .findByTransactionReferenceAndWallet_UserId(
                transactionReference,
                userId
            )
            .orElseThrow(() -> new WalletTransactionNotFoundException(
                "Transaction not found: " + transactionReference
            ));

    return mapToTransactionHistoryResponse(transaction);
}

    @Transactional
public TransferResponse transferMoney(
        Long senderUserId,
        TransferRequest request) {

    // 1. Find sender wallet ID
Long senderWalletId = walletRepository.findWalletIdByUserId(senderUserId)
    .orElseThrow(() -> new WalletNotFoundException(
        "Sender wallet not found"
    ));

// 2. Find receiver wallet ID
Long receiverWalletId = walletRepository
    .findWalletIdByWalletNumber(request.getReceiverWalletNumber())
    .orElseThrow(() -> new WalletNotFoundException(
        "Receiver wallet not found"
    ));

// 3. Prevent self-transfer
if (senderWalletId.equals(receiverWalletId)) {
    throw new IllegalArgumentException(
        "You cannot transfer money to your own wallet"
    );
}

// 4. Lock both wallets in ascending ID order
List<Long> walletIds = new ArrayList<>(
    List.of(senderWalletId, receiverWalletId)
);

walletIds.sort(Comparator.naturalOrder());

List<Wallet> lockedWallets =
    walletRepository.findWalletsForUpdate(walletIds);

if (lockedWallets.size() != 2) {
    throw new WalletNotFoundException(
        "Sender or receiver wallet not found"
    );
}

// 5. Identify the locked sender and receiver
Wallet lockedSender = lockedWallets.stream()
    .filter(w -> w.getId().equals(senderWalletId))
    .findFirst()
    .orElseThrow(() -> new WalletNotFoundException(
        "Sender wallet not found"
    ));

Wallet lockedReceiver = lockedWallets.stream()
    .filter(w -> w.getId().equals(receiverWalletId))
    .findFirst()
    .orElseThrow(() -> new WalletNotFoundException(
        "Receiver wallet not found"
    ));

    // 6. Validate wallet statuses
    if (lockedSender.getStatus() != WalletStatus.ACTIVE) {
        throw new WalletNotActiveException(
            "Sender wallet is not active"
        );
    }

    if (lockedReceiver.getStatus() != WalletStatus.ACTIVE) {
        throw new WalletNotActiveException(
            "Receiver wallet is not active"
        );
    }

    // 7. Validate amount
    BigDecimal amount = request.getAmount();

    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalArgumentException(
            "Transfer amount must be greater than zero"
        );
    }

    // 8. Validate currency
    if (!lockedSender.getCurrency().equals(lockedReceiver.getCurrency())) {
        throw new IllegalArgumentException(
            "Transfers between different currencies are not supported"
        );
    }

    // 9. Check sufficient balance
    BigDecimal senderBalance = lockedSender.getBalance();

    if (senderBalance.compareTo(amount) < 0) {
        throw new InsufficientBalanceException(
            "Insufficient balance. Available balance: " + senderBalance
        );
    }

    // 10. Calculate updated balances
    BigDecimal senderBalanceAfter = senderBalance.subtract(amount);

    BigDecimal receiverBalanceAfter =
        lockedReceiver.getBalance().add(amount);

    // 11. Update both wallets
    lockedSender.setBalance(senderBalanceAfter);
    lockedReceiver.setBalance(receiverBalanceAfter);

    walletRepository.saveAllAndFlush(
        List.of(lockedSender, lockedReceiver)
    );

    // 12. Generate references
    String transferReference = generateTransferReference();

    String debitReference = generateTransactionReference();
    String creditReference = generateTransactionReference();

    // 13. Create sender debit transaction
    WalletTransaction debitTransaction = WalletTransaction.builder()
        .wallet(lockedSender)
        .transactionReference(debitReference)
        .transferReference(transferReference)
        .transactionType(TransactionType.WITHDRAWAL)
        .amount(amount)
        .balanceAfter(senderBalanceAfter)
        .currency(lockedSender.getCurrency())
        .status(TransactionStatus.SUCCESS)
        .description(request.getDescription())
        .build();

    // 14. Create receiver credit transaction
    WalletTransaction creditTransaction = WalletTransaction.builder()
        .wallet(lockedReceiver)
        .transactionReference(creditReference)
        .transferReference(transferReference)
        .transactionType(TransactionType.DEPOSIT)
        .amount(amount)
        .balanceAfter(receiverBalanceAfter)
        .currency(lockedReceiver.getCurrency())
        .status(TransactionStatus.SUCCESS)
        .description(request.getDescription())
        .build();

    // 15. Save both transaction records
    List<WalletTransaction> savedTransactions =
        walletTransactionRepository.saveAllAndFlush(
            List.of(debitTransaction, creditTransaction)
        );

    WalletTransaction savedDebit = savedTransactions.get(0);
    WalletTransaction savedCredit = savedTransactions.get(1);

   // Sender notification
saveNotificationEvent(
        "TRANSFER_SENT",
        lockedSender.getUserId(),
        lockedSender.getId(),
        savedDebit.getTransactionReference(),
        transferReference,
        "WITHDRAWAL",
        amount,
        senderBalanceAfter,
        lockedSender.getCurrency(),
        request.getDescription(),
        "wallet.transfer.sent"
);

// Receiver notification
saveNotificationEvent(
        "TRANSFER_RECEIVED",
        lockedReceiver.getUserId(),
        lockedReceiver.getId(),
        savedCredit.getTransactionReference(),
        transferReference,
        "DEPOSIT",
        amount,
        receiverBalanceAfter,
        lockedReceiver.getCurrency(),
        request.getDescription(),
        "wallet.transfer.received"
);

    // 16. Return transfer response
    return TransferResponse.builder()
        .transferReference(transferReference)
        .senderTransactionId(savedDebit.getId())
        .receiverTransactionId(savedCredit.getId())
        .senderWalletId(lockedSender.getId())
        .receiverWalletId(lockedReceiver.getId())
        .amount(amount)
        .currency(lockedSender.getCurrency())
        .senderBalanceAfter(senderBalanceAfter)
        .receiverBalanceAfter(receiverBalanceAfter)
        .status(TransactionStatus.SUCCESS)
        .description(request.getDescription())
        .createdAt(savedDebit.getCreatedAt())
        .build();
}

    @Transactional(readOnly = true)
public WalletResponse getWalletDetails(Long userId) {

    Wallet wallet = walletRepository.findByUserId(userId)
            .orElseThrow(() -> new WalletNotFoundException(
                    "Wallet not found for user ID: " + userId
            ));

    return WalletResponse.builder()
            .walletId(wallet.getId())
            .userId(wallet.getUserId())
            .walletNumber(wallet.getWalletNumber())
            .balance(wallet.getBalance())
            .currency(wallet.getCurrency())
            .status(wallet.getStatus())
            .createdAt(wallet.getCreatedAt())
            .build();
}

@Transactional(readOnly = true)
public WalletBalanceResponse getWalletBalance(Long userId) {

    Wallet wallet = walletRepository.findByUserId(userId)
            .orElseThrow(() -> new WalletNotFoundException(
                    "Wallet not found for user ID: " + userId
            ));

    return WalletBalanceResponse.builder()
            .walletId(wallet.getId())
            .balance(wallet.getBalance())
            .currency(wallet.getCurrency())
            .build();
}

@Transactional
public DepositResponse depositMoney(
        Long userId,
        DepositRequest request) {

    // 1. Lock and fetch the authenticated user's wallet
    Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
            .orElseThrow(() -> new WalletNotFoundException(
                    "Wallet not found for user ID: " + userId
            ));

    // 2. Check wallet status
    if (wallet.getStatus() != WalletStatus.ACTIVE) {
        throw new WalletNotActiveException(
                "Cannot deposit into a wallet that is not active"
        );
    }

    // 3. Validate the amount at the service layer too
    BigDecimal amount = request.getAmount();

    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalArgumentException(
                "Deposit amount must be greater than zero"
        );
    }

    // 4. Update wallet balance
    BigDecimal updatedBalance = wallet.getBalance().add(amount);

    wallet.setBalance(updatedBalance);

    Wallet savedWallet = walletRepository.saveAndFlush(wallet);

    // 5. Create transaction record
    WalletTransaction transaction = WalletTransaction.builder()
            .wallet(savedWallet)
            .transactionReference(generateTransactionReference())
            .transactionType(TransactionType.DEPOSIT)
            .amount(amount)
            .balanceAfter(updatedBalance)
            .currency(savedWallet.getCurrency())
            .status(TransactionStatus.SUCCESS)
            .description(request.getDescription())
            .build();

    WalletTransaction savedTransaction =
            walletTransactionRepository.save(transaction);

            log.info(
    "Deposit successful. Outbox event saved. UserId={}, WalletId={}, TransactionReference={}",
    savedWallet.getUserId(),
    savedWallet.getId(),
    savedTransaction.getTransactionReference()
);

        saveNotificationEvent(
        "DEPOSIT_SUCCESS",
        savedWallet.getUserId(),
        savedWallet.getId(),
        savedTransaction.getTransactionReference(),
        null,
        "DEPOSIT",
        savedTransaction.getAmount(),
        savedTransaction.getBalanceAfter(),
        savedTransaction.getCurrency(),
        savedTransaction.getDescription(),
        "wallet.deposit.success"
);

    // 6. Return response
    return DepositResponse.builder()
            .transactionId(savedTransaction.getId())
            .transactionReference(savedTransaction.getTransactionReference())
            .walletId(savedWallet.getId())
            .transactionType(savedTransaction.getTransactionType())
            .amount(savedTransaction.getAmount())
            .balanceAfter(savedTransaction.getBalanceAfter())
            .currency(savedTransaction.getCurrency())
            .status(savedTransaction.getStatus())
            .description(savedTransaction.getDescription())
            .createdAt(savedTransaction.getCreatedAt())
            .build();
}

private String generateTransactionReference() {
    return "TXN-" + UUID.randomUUID()
            .toString()
            .replace("-", "")
            .toUpperCase();
}


@Transactional
public DepositResponse withdrawMoney(
        Long userId,
        WithdrawalRequest request) {

    // 1. Lock and fetch the authenticated user's wallet
    Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
            .orElseThrow(() -> new WalletNotFoundException(
                    "Wallet not found for user ID: " + userId
            ));

    // 2. Check wallet status
    if (wallet.getStatus() != WalletStatus.ACTIVE) {
        throw new WalletNotActiveException(
                "Cannot withdraw from a wallet that is not active"
        );
    }

    // 3. Validate withdrawal amount
    BigDecimal amount = request.getAmount();

    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalArgumentException(
                "Withdrawal amount must be greater than zero"
        );
    }

    // 4. Check available balance
    BigDecimal currentBalance = wallet.getBalance();

    if (currentBalance.compareTo(amount) < 0) {
        throw new InsufficientBalanceException(
                "Insufficient balance. Available balance: "
                        + currentBalance
        );
    }

    // 5. Deduct amount from wallet
    BigDecimal updatedBalance = currentBalance.subtract(amount);

    wallet.setBalance(updatedBalance);

    Wallet savedWallet = walletRepository.saveAndFlush(wallet);

    // 6. Create withdrawal transaction record
    WalletTransaction transaction = WalletTransaction.builder()
            .wallet(savedWallet)
            .transactionReference(generateTransactionReference())
            .transactionType(TransactionType.WITHDRAWAL)
            .amount(amount)
            .balanceAfter(updatedBalance)
            .currency(savedWallet.getCurrency())
            .status(TransactionStatus.SUCCESS)
            .description(request.getDescription())
            .build();

    WalletTransaction savedTransaction =
            walletTransactionRepository.save(transaction);

        saveNotificationEvent(
        "WITHDRAWAL_SUCCESS",
        savedWallet.getUserId(),
        savedWallet.getId(),
        savedTransaction.getTransactionReference(),
        null,
        "WITHDRAWAL",
        savedTransaction.getAmount(),
        savedTransaction.getBalanceAfter(),
        savedTransaction.getCurrency(),
        savedTransaction.getDescription(),
        "wallet.withdrawal.success"
);

    // 7. Return withdrawal response
    return DepositResponse.builder()
            .transactionId(savedTransaction.getId())
            .transactionReference(savedTransaction.getTransactionReference())
            .walletId(savedWallet.getId())
            .transactionType(savedTransaction.getTransactionType())
            .amount(savedTransaction.getAmount())
            .balanceAfter(savedTransaction.getBalanceAfter())
            .currency(savedTransaction.getCurrency())
            .status(savedTransaction.getStatus())
            .description(savedTransaction.getDescription())
            .createdAt(savedTransaction.getCreatedAt())
            .build();
}

}
