package com.schwab.fde.transaction.service;

import com.schwab.fde.transaction.model.TransactionRequestDto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Encapsulates business validation rules (L2-FR-02).
 * Separated from input handling to satisfy L2-FR-10.
 */
@Service
public class ValidationService {

    /**
     * Validate business rules beyond basic field presence.
     *
     * @return null if valid, or a failure reason string.
     */
    public String validate(TransactionRequestDto dto) {
        // Amount must be positive
        if (dto.getAmount() == null || dto.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return "Amount must be positive; received: " + dto.getAmount();
        }
        // AccountId must follow expected format (simple check)
        if (!dto.getAccountId().matches("ACC-\\d+")) {
            return "Invalid accountId format: " + dto.getAccountId();
        }
        return null; // valid
    }
}
