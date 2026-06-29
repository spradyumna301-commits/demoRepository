package com.schwab.fde.transaction.repository;

import com.schwab.fde.transaction.model.TransactionRequest;
import com.schwab.fde.transaction.model.TransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<TransactionRequest, Long> {

    /** Idempotency check: has this transactionId already been fully processed? */
    Optional<TransactionRequest> findByTransactionId(String transactionId);

    /** Check for duplicate requestId to catch replay attacks. */
    Optional<TransactionRequest> findByRequestId(String requestId);

    /** For sequence-based ordering: find the max processed sequence for an account. */
    @Query("SELECT MAX(t.sequence) FROM TransactionRequest t " +
           "WHERE t.accountId = :accountId AND t.status = 'PROCESSED'")
    Optional<Integer> findMaxProcessedSequenceByAccount(@Param("accountId") String accountId);

    /** Fetch all RETRY_PENDING transactions for retry processor. */
    List<TransactionRequest> findByStatus(TransactionStatus status);

    /** Fetch all PENDING_SEQUENCE for an account, ordered for drain. */
    List<TransactionRequest> findByAccountIdAndStatusOrderBySequenceAsc(
            String accountId, TransactionStatus status);

    /** Count by status for summary report (L2-FR-11). */
    @Query("SELECT t.status, COUNT(t) FROM TransactionRequest t GROUP BY t.status")
    List<Object[]> countGroupByStatus();
}
