package com.portfolio.attribution.model.response;

public class GroupContribution {

    private String groupName;
    private Double contributionPct;
    private String pricingMode; // PRIMARY or FALLBACK_USED

    public GroupContribution(String groupName, Double contributionPct, String pricingMode) {
        this.groupName = groupName;
        this.contributionPct = contributionPct;
        this.pricingMode = pricingMode;
    }

    public String getGroupName() { return groupName; }
    public Double getContributionPct() { return contributionPct; }
    public String getPricingMode() { return pricingMode; }
}
