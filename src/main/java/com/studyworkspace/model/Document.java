package com.studyworkspace.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Document {
    private int id;
    private Integer folderId;
    private String folderName = "Unfiled";
    private Integer subjectId;
    private String subjectName = "";
    private Integer topicId;
    private String topicName = "";
    private String name = "";
    private String filePath = "";
    private StorageMode storageMode = StorageMode.REFERENCE;
    private String format = "";
    private long fileSize;
    private LocalDateTime addedAt;
    private LocalDateTime updatedAt;
    private String notes = "";
    private boolean missing;
    private final List<Tag> tags = new ArrayList<Tag>();
    private final List<Integer> tagIds = new ArrayList<Integer>();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Integer getFolderId() { return folderId; }
    public void setFolderId(Integer folderId) { this.folderId = folderId; }
    public String getFolderName() { return folderName; }
    public void setFolderName(String folderName) { this.folderName = folderName == null ? "Unfiled" : folderName; }
    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName == null ? "" : subjectName; }
    public Integer getTopicId() { return topicId; }
    public void setTopicId(Integer topicId) { this.topicId = topicId; }
    public String getTopicName() { return topicName; }
    public void setTopicName(String topicName) { this.topicName = topicName == null ? "" : topicName; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath == null ? "" : filePath; }
    public StorageMode getStorageMode() { return storageMode; }
    public void setStorageMode(StorageMode storageMode) { this.storageMode = storageMode == null ? StorageMode.REFERENCE : storageMode; }
    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format == null ? "" : format.toUpperCase(); }
    public long getFileSize() { return fileSize; }
    public void setFileSize(long fileSize) { this.fileSize = Math.max(0, fileSize); }
    public LocalDateTime getAddedAt() { return addedAt; }
    public void setAddedAt(LocalDateTime addedAt) { this.addedAt = addedAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }
    public boolean isMissing() { return missing; }
    public void setMissing(boolean missing) { this.missing = missing; }
    public List<Tag> getTags() { return tags; }
    public List<Integer> getTagIds() { return tagIds; }
}
