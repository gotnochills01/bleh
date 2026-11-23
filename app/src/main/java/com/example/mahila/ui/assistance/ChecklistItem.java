package com.example.mahila.ui.assistance;

public class ChecklistItem {
    private final String id;
    private final String title;
    private final String subtitle;
    private final String iconEmoji;
    private boolean isCompleted;

    public ChecklistItem(String id, String title, String subtitle, String iconEmoji, boolean isCompleted) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.iconEmoji = iconEmoji;
        this.isCompleted = isCompleted;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getSubtitle() { return subtitle; }
    public String getIconEmoji() { return iconEmoji; }
    public boolean isCompleted() { return isCompleted; }
    public void setCompleted(boolean completed) { isCompleted = completed; }
}
