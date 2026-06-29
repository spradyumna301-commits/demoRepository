package com.schwab.fde.transaction.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Inbound DTO representing a single transaction request.
 * Validation annotations enforce mandatory-field checks (L2-FR-02).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionRequestDto {

    @NotBlank(message = "transactionId is mandatory")
    private String transactionId;

    @NotBlank(message = "requestId is mandatory")
    private String requestId;

    @NotNull(message = "sequence is mandatory")
    @Positive(message = "sequence must be a positive integer")
    private Integer sequence;

    @NotBlank(message = "accountId is mandatory")
    private String accountId;

    @NotNull(message = "type is mandatory")
    private TransactionType type;

    @NotNull(message = "amount is mandatory")
    private BigDecimal amount;
}
