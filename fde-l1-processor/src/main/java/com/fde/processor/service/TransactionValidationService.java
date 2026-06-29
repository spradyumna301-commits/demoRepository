package com.fde.processor.service;

import com.fde.processor.model.request.TransactionRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * ValidationAgent Instructions:
 * ─────────────────────────────
 * Validate each transaction request against mandatory field rules before processing.
 * Rules:
 * - transactionId must not be null or blank.
 * - accountId must not be null or blank.
 * - transactionType must be one of: CREDIT, DEBIT, REVERSAL.
 * - amount must be non-null and greater than 0.
 * - currency must not be null or blank.
 * Return a list of all validation errors found (not just the first).
 */
@Service
public class TransactionValidationService {

    private static final Set<String> VALID_TYPES = Set.of("CREDIT", "DEBIT", "REVERSAL");

    /**
     * Returns a list of validation error messages, empty if valid.
     */
    public List<String> validate(TransactionRequest req) {
        List<String> errors = new ArrayList<>();

        if (isBlank(req.getTransactionId())) {
            errors.add("transactionId is required");
        }
        if (isBlank(req.getAccountId())) {
            errors.add("accountId is required");
        }
        if (isBlank(req.getTransactionType())) {
            errors.add("transactionType is required");
        } else if (!VALID_TYPES.contains(req.getTransactionType().toUpperCase())) {
            errors.add("transactionType must be one of: CREDIT, DEBIT, REVERSAL — got: " + req.getTransactionType());
        }
        if (req.getAmount() == null) {
            errors.add("amount is required");
        } else if (req.getAmount() <= 0) {
            errors.add("amount must be greater than 0");
        }
        if (isBlank(req.getCurrency())) {
            errors.add("currency is required");
        }

        return errors;
    }

    public boolean isValid(TransactionRequest req) {
        return validate(req).isEmpty();
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
