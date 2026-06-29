package com.fde.processor.model.response;

public class ProcessingSummary {

    private int totalReceived;
    private int totalProcessed;
    private int totalDuplicates;
    private int totalFailed;

    public ProcessingSummary(int totalReceived, int totalProcessed,
                              int totalDuplicates, int totalFailed) {
        this.totalReceived   = totalReceived;
        this.totalProcessed  = totalProcessed;
        this.totalDuplicates = totalDuplicates;
        this.totalFailed     = totalFailed;
    }

    public int getTotalReceived()   { return totalReceived; }
    public int getTotalProcessed()  { return totalProcessed; }
    public int getTotalDuplicates() { return totalDuplicates; }
    public int getTotalFailed()     { return totalFailed; }
}
