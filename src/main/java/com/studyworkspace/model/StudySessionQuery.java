package com.studyworkspace.model;

import java.time.LocalDate;

public class StudySessionQuery {
    public enum Sort {
        NEWEST, OLDEST, LONGEST, SHORTEST, SUBJECT, REFLECTION
    }

    private Integer subjectId;
    private Integer topicId;
    private String sourceType; // ALL, POMODORO, SCHEDULE, MANUAL
    private String reflectionStatus; // ALL, WITH, WITHOUT
    private LocalDate fromDate;
    private LocalDate toDate;
    private Integer minMinutes;
    private Integer maxMinutes;
    private String search;
    private Sort sort = Sort.NEWEST;
    private int limit = 25;
    private int offset = 0;

    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public Integer getTopicId() { return topicId; }
    public void setTopicId(Integer topicId) { this.topicId = topicId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getReflectionStatus() { return reflectionStatus; }
    public void setReflectionStatus(String reflectionStatus) { this.reflectionStatus = reflectionStatus; }
    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }
    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }
    public Integer getMinMinutes() { return minMinutes; }
    public void setMinMinutes(Integer minMinutes) { this.minMinutes = minMinutes; }
    public Integer getMaxMinutes() { return maxMinutes; }
    public void setMaxMinutes(Integer maxMinutes) { this.maxMinutes = maxMinutes; }
    public String getSearch() { return search; }
    public void setSearch(String search) { this.search = search; }
    public Sort getSort() { return sort == null ? Sort.NEWEST : sort; }
    public void setSort(Sort sort) { this.sort = sort; }
    public int getLimit() { return limit; }
    public void setLimit(int limit) { this.limit = Math.max(1, limit); }
    public int getOffset() { return offset; }
    public void setOffset(int offset) { this.offset = Math.max(0, offset); }
}
