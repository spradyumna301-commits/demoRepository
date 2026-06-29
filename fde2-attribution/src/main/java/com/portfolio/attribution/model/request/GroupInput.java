package com.portfolio.attribution.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class GroupInput {

    @NotBlank(message = "groupName is required")
    private String groupName;

    @NotNull(message = "weightPct is required")
    private Double weightPct;

    // null means pricing is unavailable — handled by fallback logic
    private Double returnPct;

    // optional fallback return, used when returnPct is null
    private Double fallbackReturnPct;

    // Getters & Setters
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }

    public Double getWeightPct() { return weightPct; }
    public void setWeightPct(Double weightPct) { this.weightPct = weightPct; }

    public Double getReturnPct() { return returnPct; }
    public void setReturnPct(Double returnPct) { this.returnPct = returnPct; }

    public Double getFallbackReturnPct() { return fallbackReturnPct; }
    public void setFallbackReturnPct(Double fallbackReturnPct) { this.fallbackReturnPct = fallbackReturnPct; }
}
