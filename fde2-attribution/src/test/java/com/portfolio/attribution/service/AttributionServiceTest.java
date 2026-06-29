package com.portfolio.attribution.service;

import com.portfolio.attribution.config.IdempotencyStore;
import com.portfolio.attribution.exception.InvalidInputException;
import com.portfolio.attribution.model.request.AttributionRequest;
import com.portfolio.attribution.model.request.GroupInput;
import com.portfolio.attribution.model.response.AttributionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AttributionServiceTest {

    private AttributionService service;

    @BeforeEach
    void setUp() {
        // Fresh idempotency store per test to avoid cross-test pollution
        service = new AttributionService(new IdempotencyStore());
    }

    // ─── Builders ────────────────────────────────────────────────────────────

    private GroupInput group(String name, double weight, Double returnPct, Double fallback) {
        GroupInput g = new GroupInput();
        g.setGroupName(name);
        g.setWeightPct(weight);
        g.setReturnPct(returnPct);
        g.setFallbackReturnPct(fallback);
        return g;
    }

    private AttributionRequest buildRequest(String id, List<GroupInput> groups) {
        AttributionRequest req = new AttributionRequest();
        req.setRequestId(id);
        req.setPortfolioId("PF-2201");
        req.setValuationDate("2026-06-14");
        req.setCurrency("USD");
        req.setRequestedBy("advisor02");
        req.setGroups(groups);
        return req;
    }

    // ─── Test 1: VALID — Spec example (Cash uses fallback) ───────────────────

    @Test
    @DisplayName("VALID: All groups processed — Cash uses fallback, status is VALID")
    void testValidWithFallback() {
        // Equity=60*1.5/100=0.9, FixedIncome=30*0.4/100=0.12, Cash=10*0.05/100=0.005
        List<GroupInput> groups = List.of(
                group("Equity",       60, 1.5,  null),
                group("FixedIncome",  30, 0.4,  null),
                group("Cash",         10, null, 0.05)
        );

        AttributionResponse resp = service.calculate(buildRequest("ATTR-2001", groups));

        assertEquals("VALID", resp.getStatus());
        assertFalse(resp.isDegraded());
        assertEquals(1.025, resp.getTotalContributionPct());

        // Verify pricing modes
        assertEquals("PRIMARY",      resp.getGroupContributions().get(0).getPricingMode());
        assertEquals("PRIMARY",      resp.getGroupContributions().get(1).getPricingMode());
        assertEquals("FALLBACK_USED",resp.getGroupContributions().get(2).getPricingMode());

        // Warning for fallback usage
        assertTrue(resp.getWarnings().stream().anyMatch(w -> w.contains("Fallback pricing used for Cash")));
    }

    // ─── Test 2: REVIEW_REQUIRED — One group missing, no fallback ────────────

    @Test
    @DisplayName("REVIEW_REQUIRED: One group has no return and no fallback")
    void testReviewRequiredOneMissingGroup() {
        List<GroupInput> groups = List.of(
                group("Equity",      60, 1.5,  null),
                group("FixedIncome", 30, 0.4,  null),
                group("Cash",        10, null, null)   // no pricing, no fallback
        );

        AttributionResponse resp = service.calculate(buildRequest("ATTR-2002", groups));

        assertEquals("REVIEW_REQUIRED", resp.getStatus());
        assertTrue(resp.getWarnings().stream().anyMatch(w -> w.contains("Cash")));
        // Only 2 groups contributed
        assertEquals(2, resp.getGroupContributions().size());
    }

    // ─── Test 3: REVIEW_REQUIRED + degraded — Multiple groups missing ─────────

    @Test
    @DisplayName("REVIEW_REQUIRED + degraded: Multiple groups missing with no fallback")
    void testDegradedMultipleMissingGroups() {
        List<GroupInput> groups = List.of(
                group("Equity",      60, 1.5,  null),
                group("FixedIncome", 30, null, null),  // missing
                group("Cash",        10, null, null)   // missing
        );

        AttributionResponse resp = service.calculate(buildRequest("ATTR-2003", groups));

        assertEquals("REVIEW_REQUIRED", resp.getStatus());
        assertTrue(resp.isDegraded());
    }

    // ─── Test 4: INVALID_INPUT — Total weight too low ─────────────────────────

    @Test
    @DisplayName("INVALID_INPUT: Total weight below 99%")
    void testInvalidWeightTooLow() {
        List<GroupInput> groups = List.of(
                group("Equity",      50, 1.5, null),
                group("FixedIncome", 30, 0.4, null)
                // total = 80 < 99
        );

        assertThrows(InvalidInputException.class,
                () -> service.calculate(buildRequest("ATTR-2004", groups)));
    }

    // ─── Test 5: INVALID_INPUT — Total weight too high ────────────────────────

    @Test
    @DisplayName("INVALID_INPUT: Total weight above 101%")
    void testInvalidWeightTooHigh() {
        List<GroupInput> groups = List.of(
                group("Equity",      70, 1.5, null),
                group("FixedIncome", 30, 0.4, null),
                group("Cash",        10, 0.1, null)
                // total = 110 > 101
        );

        assertThrows(InvalidInputException.class,
                () -> service.calculate(buildRequest("ATTR-2005", groups)));
    }

    // ─── Test 6: Idempotency — Same requestId returns cached result ───────────

    @Test
    @DisplayName("Idempotency: Duplicate requestId returns same cached response")
    void testIdempotency() {
        List<GroupInput> groups = List.of(
                group("Equity",      60, 1.5, null),
                group("FixedIncome", 30, 0.4, null),
                group("Cash",        10, 0.1, null)
        );

        AttributionRequest req = buildRequest("ATTR-2006", groups);

        AttributionResponse first  = service.calculate(req);
        AttributionResponse second = service.calculate(req);

        // Must be same object (cached)
        assertSame(first, second);
        assertEquals(first.getProcessedAt(), second.getProcessedAt());
    }

    // ─── Test 7: All PRIMARY pricing, no fallback, no warnings ───────────────

    @Test
    @DisplayName("VALID: All groups have primary pricing — clean result")
    void testAllPrimary() {
        List<GroupInput> groups = List.of(
                group("Equity",      60, 1.5, null),
                group("FixedIncome", 30, 0.4, null),
                group("Cash",        10, 0.2, null)
        );

        AttributionResponse resp = service.calculate(buildRequest("ATTR-2007", groups));

        assertEquals("VALID", resp.getStatus());
        assertFalse(resp.isDegraded());
        assertTrue(resp.getWarnings().isEmpty());
        resp.getGroupContributions().forEach(g ->
                assertEquals("PRIMARY", g.getPricingMode()));
        // 60*1.5/100 + 30*0.4/100 + 10*0.2/100 = 0.9 + 0.12 + 0.02 = 1.04
        assertEquals(1.04, resp.getTotalContributionPct());
    }
}
