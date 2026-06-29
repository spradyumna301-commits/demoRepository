package com.schwab.fde.transaction.controller;

import com.schwab.fde.transaction.model.ProcessingSummary;
import com.schwab.fde.transaction.model.TransactionRequest;
import com.schwab.fde.transaction.model.TransactionRequestDto;
import com.schwab.fde.transaction.repository.TransactionRepository;
import com.schwab.fde.transaction.service.TransactionProcessingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API exposing transaction processing endpoints.
 * Acts as a replaceable input adapter (L2-FR-01):
 * in production, this could be swapped for a Kafka consumer or file reader.
 */
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
@Slf4j
public class TransactionController {

    private final TransactionProcessingService processingService;
    private final TransactionRepository repository;

    /**
     * POST /api/transactions
     * Process a single transaction request.
     */
    @PostMapping
    public ResponseEntity<TransactionRequest> processTransaction(
            @Valid @RequestBody TransactionRequestDto dto) {
        TransactionRequest result = processingService.process(dto);
        return ResponseEntity.ok(result);
    }

    /**
     * POST /api/transactions/batch
     * Process a batch of transactions and return a summary.
     */
    @PostMapping("/batch")
    public ResponseEntity<ProcessingSummary> processBatch(
            @Valid @RequestBody List<TransactionRequestDto> dtos) {
        ProcessingSummary summary = processingService.processBatch(dtos);
        return ResponseEntity.ok(summary);
    }

    /**
     * GET /api/transactions
     * Retrieve all transactions (for observability / debugging).
     */
    @GetMapping
    public ResponseEntity<List<TransactionRequest>> getAllTransactions() {
        return ResponseEntity.ok(repository.findAll());
    }

    /**
     * GET /api/transactions/summary
     * Get current processing summary with counts by status (L2-FR-11).
     */
    @GetMapping("/summary")
    public ResponseEntity<ProcessingSummary> getSummary() {
        return ResponseEntity.ok(processingService.buildSummary());
    }

    /**
     * POST /api/transactions/retry
     * Manually trigger retry processing (for testing / ops use).
     */
    @PostMapping("/retry")
    public ResponseEntity<String> triggerRetry() {
        processingService.retryPending();
        return ResponseEntity.ok("Retry processing triggered");
    }
}
