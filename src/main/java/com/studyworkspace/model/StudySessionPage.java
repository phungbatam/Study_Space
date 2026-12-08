package com.studyworkspace.model;

import java.util.ArrayList;
import java.util.List;

public class StudySessionPage {
    private List<StudySession> items = new ArrayList<StudySession>();
    private int totalCount;
    private long totalMinutes;
    private int reflectionCount;
    private int offset;
    private int limit;

    public List<StudySession> getItems() { return items; }
    public void setItems(List<StudySession> items) { this.items = items == null ? new ArrayList<StudySession>() : items; }
    public int getTotalCount() { return totalCount; }
    public void setTotalCount(int totalCount) { this.totalCount = totalCount; }
    public long getTotalMinutes() { return totalMinutes; }
    public void setTotalMinutes(long totalMinutes) { this.totalMinutes = totalMinutes; }
    public int getReflectionCount() { return reflectionCount; }
    public void setReflectionCount(int reflectionCount) { this.reflectionCount = reflectionCount; }
    public int getOffset() { return offset; }
    public void setOffset(int offset) { this.offset = offset; }
    public int getLimit() { return limit; }
    public void setLimit(int limit) { this.limit = limit; }
    public double getAverageMinutes() { return totalCount == 0 ? 0 : (double) totalMinutes / (double) totalCount; }
    public int getReflectionCompletionPercent() { return totalCount == 0 ? 0 : (int) Math.round(reflectionCount * 100.0 / totalCount); }
}
