package com.example.mahila.ui.assistance;

public class AssistanceHelpline {
    private final String title;
    private final String number;
    private final String description;
    private final String availabilityNote;

    public AssistanceHelpline(String title, String number, String description, String availabilityNote) {
        this.title = title;
        this.number = number;
        this.description = description;
        this.availabilityNote = availabilityNote;
    }

    public String getTitle() { return title; }
    public String getNumber() { return number; }
    public String getDescription() { return description; }
    public String getAvailabilityNote() { return availabilityNote; }
}
