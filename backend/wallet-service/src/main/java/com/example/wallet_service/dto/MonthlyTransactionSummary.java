package com.example.wallet_service.dto;

import java.math.BigDecimal;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class MonthlyTransactionSummary {
    private int year;

    private int month;

    private String monthName;

    private BigDecimal deposits;

    private BigDecimal withdrawals;

    private BigDecimal transfers;

    private long depositCount;

    private long withdrawalCount;

    private long transferCount;

    private BigDecimal netCashFlow;
}
