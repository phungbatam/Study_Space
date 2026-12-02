package com.studyworkspace.model;

import java.time.LocalDateTime;

public class NotificationJob {
    private int id;
    private NotificationKind kind = NotificationKind.TASK_DEADLINE;
    private NotificationEntityType entityType = NotificationEntityType.TASK;
    private int entityId;
    private String occurrenceKey = "";
    private LocalDateTime fireAt;
    private NotificationStatus status = NotificationStatus.PENDING;
    private String title = "";
    private String body = "";
    private String dedupeKey = "";
    private LocalDateTime createdAt;
    private LocalDateTime sentAt;
    private LocalDateTime snoozeUntil;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public NotificationKind getKind() { return kind; }
    public void setKind(NotificationKind kind) { this.kind = kind == null ? NotificationKind.TASK_DEADLINE : kind; }
    public NotificationEntityType getEntityType() { return entityType; }
    public void setEntityType(NotificationEntityType entityType) {
        this.entityType = entityType == null ? NotificationEntityType.TASK : entityType;
    }
    public int getEntityId() { return entityId; }
    public void setEntityId(int entityId) { this.entityId = entityId; }
    public String getOccurrenceKey() { return occurrenceKey; }
    public void setOccurrenceKey(String occurrenceKey) {
        this.occurrenceKey = occurrenceKey == null ? "" : occurrenceKey;
    }
    public LocalDateTime getFireAt() { return fireAt; }
    public void setFireAt(LocalDateTime fireAt) { this.fireAt = fireAt; }
    public NotificationStatus getStatus() { return status; }
    public void setStatus(NotificationStatus status) {
        this.status = status == null ? NotificationStatus.PENDING : status;
    }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title == null ? "" : title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body == null ? "" : body; }
    public String getDedupeKey() { return dedupeKey; }
    public void setDedupeKey(String dedupeKey) { this.dedupeKey = dedupeKey == null ? "" : dedupeKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
    public LocalDateTime getSnoozeUntil() { return snoozeUntil; }
    public void setSnoozeUntil(LocalDateTime snoozeUntil) { this.snoozeUntil = snoozeUntil; }
}
