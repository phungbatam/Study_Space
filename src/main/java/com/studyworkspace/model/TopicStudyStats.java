package com.studyworkspace.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class TopicStudyStats {
    private int topicId;
    private Integer subjectId;
    private String topicName = "";
    private String subjectName = "";
    private long totalMinutes;
    private int sessionCount;
    private LocalDateTime lastStudiedAt;
    private long averageMinutes;

    public int getTopicId() { return topicId; }
    public void setTopicId(int topicId) { this.topicId = topicId; }
    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public String getTopicName() { return topicName; }
    public void setTopicName(String topicName) { this.topicName = topicName == null ? "" : topicName; }
    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName == null ? "" : subjectName; }
    public long getTotalMinutes() { return totalMinutes; }
    public void setTotalMinutes(long totalMinutes) { this.totalMinutes = Math.max(0, totalMinutes); }
    public int getSessionCount() { return sessionCount; }
    public void setSessionCount(int sessionCount) { this.sessionCount = Math.max(0, sessionCount); }
    public LocalDateTime getLastStudiedAt() { return lastStudiedAt; }
    public void setLastStudiedAt(LocalDateTime lastStudiedAt) { this.lastStudiedAt = lastStudiedAt; }
    public long getAverageMinutes() { return averageMinutes; }
    public void setAverageMinutes(long averageMinutes) { this.averageMinutes = Math.max(0, averageMinutes); }
}
