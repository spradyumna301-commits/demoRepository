package com.portfolio.attribution.service;

import com.portfolio.attribution.config.IdempotencyStore;
import com.portfolio.attribution.exception.InvalidInputException;
import com.portfolio.attribution.model.request.AttributionRequest;
import com.portfolio.attribution.model.request.GroupInput;
import com.portfolio.attribution.model.response.AttributionResponse;
import com.portfolio.attribution.model.response.GroupContribution;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * ResiliencyReviewer Agent Instructions:
 * ─────────────────────────────────────
 * This service must behave predictably under partial input failure:
 * 1. If returnPct is null but fallbackReturnPct is provided → use fallback, mark pricingMode=FALLBACK_USED.
 * 2. If returnPct is null and no fallback → mark that group as missing, set status=REVIEW_REQUIRED.
 * 3. If MORE than one group is missing and has no fallback → set degraded=true, status=REVIEW_REQUIRED.
 * 4. Weight total must be in [99%, 101%] — reject with INVALID_INPUT otherwise.
 * 5. Same requestId in same run = return cached response (idempotency).
 * 6. Always emit warnings describing fallback usage and missing groups for observability.
 */
@Service
public class AttributionService {

    private static final Logger log = LoggerFactory.getLogger(AttributionService.class);

    private static final double MIN_WEIGHT = 99.0;
    private static final double MAX_WEIGHT = 101.0;

    private final IdempotencyStore idempotencyStore;

    public AttributionService(IdempotencyStore idempotencyStore) {
        this.idempotencyStore = idempotencyStore;
    }

    public AttributionResponse calculate(AttributionRequest request) {
        String requestId = request.getRequestId();
        log.info("[{}] Received attribution request for portfolio {}", requestId, request.getPortfolioId());

        // ── Rule 14: Idempotency ──────────────────────────────────────────────
        if (idempotencyStore.contains(requestId)) {
            log.info("[{}] Duplicate request detected — returning cached result", requestId);
            return idempotencyStore.get(requestId);
        }

        // ── Rule 8: Validate total weight ─────────────────────────────────────
        double totalWeight = request.getGroups().stream()
                .mapToDouble(GroupInput::getWeightPct)
                .sum();

        if (totalWeight < MIN_WEIGHT || totalWeight > MAX_WEIGHT) {
            throw new InvalidInputException(
                    String.format("Total weight %.2f%% is outside the allowed range [99%%, 101%%].", totalWeight));
        }

        List<GroupContribution> groupContributions = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> missingGroups = new ArrayList<>();
        boolean anyFallbackUsed = false;

        // ── Rules 9–13: Process each group ───────────────────────────────────
        for (GroupInput group : request.getGroups()) {
            String name = group.getGroupName();
            double weight = group.getWeightPct();

            if (group.getReturnPct() != null) {
                // Rule 9: PRIMARY pricing available
                double contribution = round(group.getWeightPct() * group.getReturnPct() / 100.0);
                groupContributions.add(new GroupContribution(name, contribution, "PRIMARY"));
                log.debug("[{}] Group {} — PRIMARY pricing, contribution={}", requestId, name, contribution);

            } else if (group.getFallbackReturnPct() != null) {
                // Rule 11: Use fallback return
                double contribution = round(weight * group.getFallbackReturnPct() / 100.0);
                groupContributions.add(new GroupContribution(name, contribution, "FALLBACK_USED"));
                warnings.add("Fallback pricing used for " + name);
                anyFallbackUsed = true;
                log.warn("[{}] Group {} — FALLBACK pricing used, contribution={}", requestId, name, contribution);

            } else {
                // Rule 12: No pricing, no fallback → degraded
                missingGroups.add(name);
                warnings.add("No pricing available for group: " + name);
                log.error("[{}] Group {} — no primary or fallback pricing available", requestId, name);
            }
        }

        // ── Rules 12–13: Status determination ────────────────────────────────
        String status;
        boolean degraded = false;

        if (!missingGroups.isEmpty()) {
            // Rule 12 & 13: One or more groups missing → REVIEW_REQUIRED
            status = "REVIEW_REQUIRED";
            degraded = missingGroups.size() > 1 || anyFallbackUsed;
            warnings.add("Missing group(s) with no fallback: " + String.join(", ", missingGroups));
        } else {
            // Rule 7 (implicit): All groups processed → VALID
            status = "VALID";
            degraded = false;
        }

        // ── Rules 10 & 15: Total contribution and metadata ───────────────────
        double totalContribution = groupContributions.stream()
                .mapToDouble(GroupContribution::getContributionPct)
                .sum();
        totalContribution = round(totalContribution);

        AttributionResponse response = AttributionResponse.builder()
                .requestId(requestId)
                .portfolioId(request.getPortfolioId())
                .valuationDate(request.getValuationDate())
                .totalContributionPct(totalContribution)
                .groupContributions(groupContributions)
                .status(status)
                .degraded(degraded)
                .warnings(warnings)
                .build();

        // ── Rule 14: Cache for idempotency ────────────────────────────────────
        idempotencyStore.put(requestId, response);

        log.info("[{}] Attribution complete — status={}, degraded={}, totalContribution={}",
                requestId, status, degraded, totalContribution);

        return response;
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
