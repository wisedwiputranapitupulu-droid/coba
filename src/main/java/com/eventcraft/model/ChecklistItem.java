package com.eventcraft.model;

public class ChecklistItem {
    private Long id;
    private Long eventId;
    private String title;
    private ChecklistCategory category;
    private String categoryLabel;
    private String deadline;
    private boolean done;

    public ChecklistItem() {}

    public ChecklistItem(String title, ChecklistCategory category, String deadline) {
        this.title = title;
        this.category = category;
        this.categoryLabel = category.getLabel();
        this.deadline = deadline;
    }

    public ChecklistItem(String title, String categoryLabel, String deadline) {
        this.title = title;
        setCategoryLabel(categoryLabel);
        this.deadline = deadline;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public ChecklistCategory getCategory() { return category; }
    public void setCategory(ChecklistCategory category) {
        this.category = category;
        this.categoryLabel = category == null ? null : category.getLabel();
    }
    public String getCategoryLabel() { return categoryLabel; }
    public void setCategoryLabel(String categoryLabel) {
        this.categoryLabel = categoryLabel;
        this.category = ChecklistCategory.fromLabel(categoryLabel).orElse(ChecklistCategory.LAINNYA);
    }
    public String getDeadline() { return deadline; }
    public void setDeadline(String deadline) { this.deadline = deadline; }
    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
}
