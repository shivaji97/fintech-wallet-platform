package com.example.wallet_service.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.wallet_service.entities.Wallet;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


@Repository
public interface WalletRepository extends JpaRepository<Wallet,Long> {
    Optional<Wallet> findByUserId(Long userId);

    Optional<Wallet> findByWalletNumber(String walletNumber);

    boolean existsByUserId(Long userId);

    boolean existsByWalletNumber(String walletNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT w FROM Wallet w WHERE w.userId = :userId")
Optional<Wallet> findByUserIdForUpdate(
        @Param("userId") Long userId
);

@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("""
    SELECT w
    FROM Wallet w
    WHERE w.id IN :walletIds
    ORDER BY w.id ASC
""")
List<Wallet> findWalletsForUpdate(
    @Param("walletIds") Collection<Long> walletIds
);

@Query("SELECT w.id FROM Wallet w WHERE w.userId = :userId")
Optional<Long> findWalletIdByUserId(@Param("userId") Long userId);

@Query("SELECT w.id FROM Wallet w WHERE w.walletNumber = :walletNumber")
Optional<Long> findWalletIdByWalletNumber(
    @Param("walletNumber") String walletNumber
);
}
