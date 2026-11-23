package com.example.mahila.ui.assistance;

public class GovScheme {
    private final String id;
    private final String title;
    private final String shortDescription;
    private final String eligibility;
    private final String benefits;
    private final String officialUrl;

    public GovScheme(String id, String title, String shortDescription, String eligibility, String benefits, String officialUrl) {
        this.id = id;
        this.title = title;
        this.shortDescription = shortDescription;
        this.eligibility = eligibility;
        this.benefits = benefits;
        this.officialUrl = officialUrl;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getShortDescription() { return shortDescription; }
    public String getEligibility() { return eligibility; }
    public String getBenefits() { return benefits; }
    public String getOfficialUrl() { return officialUrl; }
}
