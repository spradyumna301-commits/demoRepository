package com.fde.processor.controller;

import com.fde.processor.model.request.BatchRequest;
import com.fde.processor.model.response.BatchResponse;
import com.fde.processor.service.TransactionBatchProcessorService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private static final Logger log = LoggerFactory.getLogger(TransactionController.class);
    private final TransactionBatchProcessorService processorService;

    public TransactionController(TransactionBatchProcessorService processorService) {
        this.processorService = processorService;
    }

    /**
     * POST /api/transactions/process
     * Accepts a batch of transaction requests and returns a processing summary.
     */
    @PostMapping("/process")
    public ResponseEntity<BatchResponse> processBatch(@Valid @RequestBody BatchRequest batch) {
        log.info("POST /api/transactions/process — batchId={}", batch.getBatchId());
        BatchResponse response = processorService.processBatch(batch);
        return ResponseEntity.ok(response);
    }
}
