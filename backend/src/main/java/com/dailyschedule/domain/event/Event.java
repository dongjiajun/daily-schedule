package com.dailyschedule.domain.event;

import com.dailyschedule.domain.tag.Tag;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public class Event {
    private Long id;
    private String title;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Boolean allDay;
    private String location;
    private String color;
    private Integer reminderMinutes;
    /** null 表示"未指定"——创建时落库为 PLANNED，更新时保留原值。 */
    private EventStatus status;
    private Long categoryId;
    private String categoryName;
    private String categoryColor;
    /** null 表示部分更新时未触及标签（保留既有）；空集合表示显式清空。 */
    private Set<Long> tagIds;
    private List<Tag> tags = new ArrayList<>();
    private Long userId;
    private LocalDateTime lastRemindedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Event() {}

    public Event(String title, LocalDateTime startTime, LocalDateTime endTime) {
        this.title = title;
        this.startTime = startTime;
        this.endTime = endTime;
        this.allDay = false;
    }

    public boolean isValid() {
        return title != null && !title.isBlank()
            && startTime != null && endTime != null
            && !endTime.isBefore(startTime);
    }

    public boolean isOverlapping(Event other) {
        return this.startTime.isBefore(other.endTime) && this.endTime.isAfter(other.startTime);
    }

    /** 计划中的日程才参与提醒和冲突检测。 */
    public boolean isActive() {
        return status == null || status == EventStatus.PLANNED;
    }

    /** 检测当前活跃日程是否与已有活跃日程存在半开区间重叠（自动排除同 ID 自身）。 */
    public boolean hasConflictWith(Collection<Event> existingEvents) {
        if (!this.isActive() || existingEvents == null || existingEvents.isEmpty()) {
            return false;
        }
        return existingEvents.stream()
            .filter(other -> other.getId() == null || !other.getId().equals(this.id))
            .filter(Event::isActive)
            .anyMatch(this::isOverlapping);
    }

    public void update(Event data) {
        if (data.title != null) this.title = data.title;
        if (data.description != null) this.description = data.description;
        if (data.startTime != null) this.startTime = data.startTime;
        if (data.endTime != null) this.endTime = data.endTime;
        if (data.allDay != null) this.allDay = data.allDay;
        if (data.location != null) this.location = data.location;
        if (data.color != null) this.color = data.color;
        if (data.reminderMinutes != null) this.reminderMinutes = data.reminderMinutes;
        if (data.status != null) this.status = data.status;
        if (data.categoryId != null) this.categoryId = data.categoryId;
        if (data.tagIds != null) this.tagIds = data.tagIds;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    public Boolean getAllDay() { return allDay; }
    public void setAllDay(Boolean allDay) { this.allDay = allDay; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public Integer getReminderMinutes() { return reminderMinutes; }
    public void setReminderMinutes(Integer reminderMinutes) { this.reminderMinutes = reminderMinutes; }
    public EventStatus getStatus() { return status; }
    public void setStatus(EventStatus status) { this.status = status; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getCategoryColor() { return categoryColor; }
    public void setCategoryColor(String categoryColor) { this.categoryColor = categoryColor; }
    public Set<Long> getTagIds() { return tagIds; }
    public void setTagIds(Set<Long> tagIds) { this.tagIds = tagIds; }
    public List<Tag> getTags() { return tags; }
    public void setTags(List<Tag> tags) { this.tags = tags; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public LocalDateTime getLastRemindedAt() { return lastRemindedAt; }
    public void setLastRemindedAt(LocalDateTime lastRemindedAt) { this.lastRemindedAt = lastRemindedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
