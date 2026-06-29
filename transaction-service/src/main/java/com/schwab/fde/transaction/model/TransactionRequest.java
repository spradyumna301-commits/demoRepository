package com.schwab.fde.transaction.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Persisted record of a transaction request.
 * Acts as the idempotency store — the combination of (transactionId, requestId)
 * is checked to prevent duplicate side effects.
 */
@Entity
@Table(name = "transaction_requests",
        indexes = {
                @Index(name = "idx_transaction_id", columnList = "transactionId"),
                @Index(name = "idx_account_sequence", columnList = "accountId, sequence")
        })
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique business transaction identifier — idempotency key. */
    @Column(nullable = false)
    private String transactionId;

    /** Unique request identifier (REQ-1, REQ-2-DUP, etc.). */
    @Column(nullable = false)
    private String requestId;

    /** Monotonically increasing sequence per account for ordering. */
    @Column(nullable = false)
    private Integer sequence;

    @Column(nullable = false)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    /** How many times retry has been attempted. */
    @Builder.Default
    private int retryCount = 0;

    private String failureReason;

    @Builder.Default
    private LocalDateTime receivedAt = LocalDateTime.now();

    private LocalDateTime processedAt;

    private LocalDateTime updatedAt;
}
