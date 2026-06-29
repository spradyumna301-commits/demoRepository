package com.portfolio.performance.service;

import com.portfolio.performance.exception.InvalidInputException;
import com.portfolio.performance.model.DailyReturnRequest;
import com.portfolio.performance.model.DailyReturnResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PerformanceCalculationServiceTest {

    private PerformanceCalculationService service;

    @BeforeEach
    void setUp() {
        service = new PerformanceCalculationService();
    }

    // ─── Helper ───────────────────────────────────────────────────────────────

    private DailyReturnRequest buildRequest(double begin, double end,
                                             double cashFlow, double benchmark,
                                             String currency) {
        DailyReturnRequest req = new DailyReturnRequest();
        req.setPortfolioId("PF-1001");
        req.setValuationDate("2026-06-14");
        req.setBeginMarketValue(begin);
        req.setEndMarketValue(end);
        req.setNetCashFlow(cashFlow);
        req.setBenchmarkReturnPct(benchmark);
        req.setCurrency(currency);
        req.setRequestedBy("advisor01");
        return req;
    }

    // ─── VALID scenario (matches spec example) ────────────────────────────────

    @Test
    @DisplayName("VALID: Standard portfolio return within all thresholds")
    void testValidReturn() {
        // (1035000 - 1000000 - 10000) / 1000000 * 100 = 2.5%
        DailyReturnRequest req = buildRequest(1_000_000, 1_035_000, 10_000, 1.8, "USD");
        DailyReturnResponse resp = service.calculateDailyReturn(req);

        assertEquals("VALID", resp.getStatus());
        assertEquals(2.5, resp.getPortfolioReturnPct());
        assertEquals(0.7, resp.getExcessReturnPct());
        assertTrue(resp.getReasons().isEmpty());
    }

    // ─── REVIEW_REQUIRED scenarios ────────────────────────────────────────────

    @Test
    @DisplayName("REVIEW_REQUIRED: Portfolio return deviates > 5% from benchmark")
    void testReviewRequiredBenchmarkDeviation() {
        // return = (1100000 - 1000000 - 0) / 1000000 * 100 = 10%
        // benchmark = 1.8 → diff = 8.2% > 5%
        DailyReturnRequest req = buildRequest(1_000_000, 1_100_000, 0, 1.8, "USD");
        DailyReturnResponse resp = service.calculateDailyReturn(req);

        assertEquals("REVIEW_REQUIRED", resp.getStatus());
        assertFalse(resp.getReasons().isEmpty());
        assertTrue(resp.getReasons().get(0).contains("deviates from benchmark"));
    }

    @Test
    @DisplayName("REVIEW_REQUIRED: Net cash flow > 20% of begin market value")
    void testReviewRequiredHighCashFlow() {
        // cashFlow = 250000 > 20% of 1000000 = 200000
        DailyReturnRequest req = buildRequest(1_000_000, 1_035_000, 250_000, 1.8, "USD");
        DailyReturnResponse resp = service.calculateDailyReturn(req);

        assertEquals("REVIEW_REQUIRED", resp.getStatus());
        assertTrue(resp.getReasons().stream()
                .anyMatch(r -> r.contains("Net cash flow")));
    }

    // ─── INVALID_INPUT scenarios ──────────────────────────────────────────────

    @Test
    @DisplayName("INVALID_INPUT: beginMarketValue is negative")
    void testInvalidNegativeBeginValue() {
        DailyReturnRequest req = buildRequest(-1000, 1_035_000, 10_000, 1.8, "USD");
        assertThrows(InvalidInputException.class,
                () -> service.calculateDailyReturn(req));
    }

    @Test
    @DisplayName("INVALID_INPUT: endMarketValue is negative")
    void testInvalidNegativeEndValue() {
        DailyReturnRequest req = buildRequest(1_000_000, -500, 10_000, 1.8, "USD");
        assertThrows(InvalidInputException.class,
                () -> service.calculateDailyReturn(req));
    }

    @Test
    @DisplayName("INVALID_INPUT: currency is null")
    void testInvalidMissingCurrency() {
        DailyReturnRequest req = buildRequest(1_000_000, 1_035_000, 10_000, 1.8, null);
        assertThrows(InvalidInputException.class,
                () -> service.calculateDailyReturn(req));
    }

    @Test
    @DisplayName("INVALID_INPUT: currency is blank string")
    void testInvalidBlankCurrency() {
        DailyReturnRequest req = buildRequest(1_000_000, 1_035_000, 10_000, 1.8, "  ");
        assertThrows(InvalidInputException.class,
                () -> service.calculateDailyReturn(req));
    }

    @Test
    @DisplayName("INVALID_INPUT: beginValue is 0 and endValue is non-zero")
    void testInvalidZeroBeginNonZeroEnd() {
        DailyReturnRequest req = buildRequest(0, 1_035_000, 10_000, 1.8, "USD");
        assertThrows(InvalidInputException.class,
                () -> service.calculateDailyReturn(req));
    }

    @Test
    @DisplayName("VALID: beginValue and endValue both zero returns 0% return")
    void testBothZeroValues() {
        DailyReturnRequest req = buildRequest(0, 0, 0, 0, "USD");
        DailyReturnResponse resp = service.calculateDailyReturn(req);
        assertEquals("VALID", resp.getStatus());
        assertEquals(0.0, resp.getPortfolioReturnPct());
    }
}
