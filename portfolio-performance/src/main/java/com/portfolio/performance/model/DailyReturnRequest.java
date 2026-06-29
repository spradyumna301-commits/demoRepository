package com.portfolio.performance.model;

import jakarta.validation.constraints.NotBlank;

public class DailyReturnRequest {

    @NotBlank(message = "portfolioId is required")
    private String portfolioId;

    @NotBlank(message = "valuationDate is required")
    private String valuationDate;

    private double beginMarketValue;
    private double endMarketValue;
    private double netCashFlow;
    private double benchmarkReturnPct;

    // currency validation is done manually per spec (reject if missing/blank)
    private String currency;

    private String requestedBy;

    // Getters and Setters
    public String getPortfolioId() { return portfolioId; }
    public void setPortfolioId(String portfolioId) { this.portfolioId = portfolioId; }

    public String getValuationDate() { return valuationDate; }
    public void setValuationDate(String valuationDate) { this.valuationDate = valuationDate; }

    public double getBeginMarketValue() { return beginMarketValue; }
    public void setBeginMarketValue(double beginMarketValue) { this.beginMarketValue = beginMarketValue; }

    public double getEndMarketValue() { return endMarketValue; }
    public void setEndMarketValue(double endMarketValue) { this.endMarketValue = endMarketValue; }

    public double getNetCashFlow() { return netCashFlow; }
    public void setNetCashFlow(double netCashFlow) { this.netCashFlow = netCashFlow; }

    public double getBenchmarkReturnPct() { return benchmarkReturnPct; }
    public void setBenchmarkReturnPct(double benchmarkReturnPct) { this.benchmarkReturnPct = benchmarkReturnPct; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
}
