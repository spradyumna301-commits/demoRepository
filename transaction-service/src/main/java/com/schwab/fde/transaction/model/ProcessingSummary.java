package com.schwab.fde.transaction.model;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * Summary report produced after batch processing (L2-FR-11).
 */
@Data
@Builder
public class ProcessingSummary {

    private int total;
    private int processed;
    private int duplicate;
    private int failed;
    private int retryPending;
    private int pendingSequence;

    /** Per-status breakdown map for observability. */
    private Map<String, Long> statusBreakdown;
}
