package com.portfolio.performance.controller;

import com.portfolio.performance.model.DailyReturnRequest;
import com.portfolio.performance.model.DailyReturnResponse;
import com.portfolio.performance.service.PerformanceCalculationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/performance")
public class PerformanceController {

    private final PerformanceCalculationService calculationService;

    public PerformanceController(PerformanceCalculationService calculationService) {
        this.calculationService = calculationService;
    }

    /**
     * POST /api/performance/daily-return
     * Calculates the daily portfolio return and classifies the result.
     */
    @PostMapping("/daily-return")
    public ResponseEntity<DailyReturnResponse> calculateDailyReturn(
            @Valid @RequestBody DailyReturnRequest request) {

        DailyReturnResponse response = calculationService.calculateDailyReturn(request);
        return ResponseEntity.ok(response);
    }
}
