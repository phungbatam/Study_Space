package com.studyworkspace.model;

import java.time.LocalDateTime;

public class SessionReflection {
    private int id;
    private int studySessionId;
    private String studiedContent = "";
    private String accomplishments = "";
    private String difficulties = "";
    private String nextSteps = "";
    private String additionalNotes = "";
    private Integer concentrationRating;
    private Integer productivityRating;
    private Integer difficultyRating;
    private Boolean objectiveCompleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getStudySessionId() { return studySessionId; }
    public void setStudySessionId(int studySessionId) { this.studySessionId = studySessionId; }
    public String getStudiedContent() { return studiedContent; }
    public void setStudiedContent(String studiedContent) { this.studiedContent = studiedContent == null ? "" : studiedContent; }
    public String getAccomplishments() { return accomplishments; }
    public void setAccomplishments(String accomplishments) { this.accomplishments = accomplishments == null ? "" : accomplishments; }
    public String getDifficulties() { return difficulties; }
    public void setDifficulties(String difficulties) { this.difficulties = difficulties == null ? "" : difficulties; }
    public String getNextSteps() { return nextSteps; }
    public void setNextSteps(String nextSteps) { this.nextSteps = nextSteps == null ? "" : nextSteps; }
    public String getAdditionalNotes() { return additionalNotes; }
    public void setAdditionalNotes(String additionalNotes) { this.additionalNotes = additionalNotes == null ? "" : additionalNotes; }
    public Integer getConcentrationRating() { return concentrationRating; }
    public void setConcentrationRating(Integer concentrationRating) { this.concentrationRating = concentrationRating; }
    public Integer getProductivityRating() { return productivityRating; }
    public void setProductivityRating(Integer productivityRating) { this.productivityRating = productivityRating; }
    public Integer getDifficultyRating() { return difficultyRating; }
    public void setDifficultyRating(Integer difficultyRating) { this.difficultyRating = difficultyRating; }
    public Boolean getObjectiveCompleted() { return objectiveCompleted; }
    public void setObjectiveCompleted(Boolean objectiveCompleted) { this.objectiveCompleted = objectiveCompleted; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
