package com.portfolio.performance.service;

import com.portfolio.performance.exception.InvalidInputException;
import com.portfolio.performance.model.DailyReturnRequest;
import com.portfolio.performance.model.DailyReturnResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * CalculationReviewer Agent Instructions:
 * - Validate all inputs strictly before any calculation.
 * - Use the formula: ((endValue - beginValue - netCashFlow) / beginValue) * 100
 * - Flag for REVIEW_REQUIRED when deviation from benchmark > 5% or |netCashFlow| > 20% of beginValue.
 * - Return VALID only when all checks pass with no anomalies.
 */
@Service
public class PerformanceCalculationService {

    private static final double BENCHMARK_DEVIATION_THRESHOLD = 5.0;
    private static final double CASH_FLOW_THRESHOLD_PCT = 0.20;

    public DailyReturnResponse calculateDailyReturn(DailyReturnRequest request) {

        // --- Rule 1: Reject if beginMarketValue < 0 or endMarketValue < 0
        if (request.getBeginMarketValue() < 0 || request.getEndMarketValue() < 0) {
            throw new InvalidInputException(
                    "beginMarketValue and endMarketValue must not be negative.");
        }

        // --- Rule 2: Reject if currency is missing
        if (request.getCurrency() == null || request.getCurrency().isBlank()) {
            throw new InvalidInputException("currency is required and must not be blank.");
        }

        // --- Rule 4: Reject if beginValue == 0 and endValue != 0
        if (request.getBeginMarketValue() == 0.0 && request.getEndMarketValue() != 0.0) {
            throw new InvalidInputException(
                    "beginMarketValue is 0 but endMarketValue is non-zero — cannot calculate return.");
        }

        // --- Rule 3: Calculate portfolio return (only valid when beginValue > 0)
        double portfolioReturnPct = 0.0;
        if (request.getBeginMarketValue() > 0) {
            portfolioReturnPct = ((request.getEndMarketValue()
                    - request.getBeginMarketValue()
                    - request.getNetCashFlow())
                    / request.getBeginMarketValue()) * 100.0;
        }

        // Round to reasonable precision
        portfolioReturnPct = round(portfolioReturnPct);

        double excessReturnPct = round(portfolioReturnPct - request.getBenchmarkReturnPct());

        // --- Rules 5 & 6: Determine status
        List<String> reasons = new ArrayList<>();

        double absDiff = Math.abs(portfolioReturnPct - request.getBenchmarkReturnPct());
        if (absDiff > BENCHMARK_DEVIATION_THRESHOLD) {
            reasons.add(String.format(
                    "Portfolio return deviates from benchmark by %.2f%% (threshold: %.1f%%)",
                    absDiff, BENCHMARK_DEVIATION_THRESHOLD));
        }

        double absCashFlowPct = Math.abs(request.getNetCashFlow())
                / request.getBeginMarketValue();
        if (absCashFlowPct > CASH_FLOW_THRESHOLD_PCT) {
            reasons.add(String.format(
                    "Net cash flow is %.2f%% of beginMarketValue (threshold: 20%%)",
                    absCashFlowPct * 100));
        }

        String status = reasons.isEmpty() ? "VALID" : "REVIEW_REQUIRED";

        return DailyReturnResponse.of(
                request.getPortfolioId(),
                request.getValuationDate(),
                portfolioReturnPct,
                request.getBenchmarkReturnPct(),
                excessReturnPct,
                status,
                reasons
        );
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
