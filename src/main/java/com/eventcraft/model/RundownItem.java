package com.eventcraft.model;

public class RundownItem {
    private Long id;
    private Long eventId;
    private String startTime;
    private String endTime;
    private String title;
    private String description;
    private String pic;

    public RundownItem() {}

    public RundownItem(String startTime, String endTime, String title, String description, String pic) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.title = title;
        this.description = description;
        this.pic = pic;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }
    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }
    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPic() { return pic; }
    public void setPic(String pic) { this.pic = pic; }
}
