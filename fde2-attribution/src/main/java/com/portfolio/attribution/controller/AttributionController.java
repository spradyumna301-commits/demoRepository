package com.portfolio.attribution.controller;

import com.portfolio.attribution.model.request.AttributionRequest;
import com.portfolio.attribution.model.response.AttributionResponse;
import com.portfolio.attribution.service.AttributionService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/performance")
public class AttributionController {

    private static final Logger log = LoggerFactory.getLogger(AttributionController.class);

    private final AttributionService attributionService;

    public AttributionController(AttributionService attributionService) {
        this.attributionService = attributionService;
    }

    /**
     * POST /api/performance/attribution
     * Calculates group contribution to return with resilient fallback pricing.
     */
    @PostMapping("/attribution")
    public ResponseEntity<AttributionResponse> calculateAttribution(
            @Valid @RequestBody AttributionRequest request) {

        log.info("POST /api/performance/attribution — requestId={}", request.getRequestId());
        AttributionResponse response = attributionService.calculate(request);
        return ResponseEntity.ok(response);
    }
}
