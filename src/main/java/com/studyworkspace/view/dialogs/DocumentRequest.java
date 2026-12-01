package com.studyworkspace.view.dialogs;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.model.StorageMode;

public class DocumentRequest {
    private Path source;
    private Integer folderId;
    private Integer subjectId;
    private StorageMode mode = StorageMode.REFERENCE;
    private String name;
    private final List<Integer> tagIds = new ArrayList<Integer>();

    public Path getSource() { return source; }
    public void setSource(Path source) { this.source = source; }
    public Integer getFolderId() { return folderId; }
    public void setFolderId(Integer folderId) { this.folderId = folderId; }
    public Integer getSubjectId() { return subjectId; }
    public void setSubjectId(Integer subjectId) { this.subjectId = subjectId; }
    public StorageMode getMode() { return mode; }
    public void setMode(StorageMode mode) { this.mode = mode == null ? StorageMode.REFERENCE : mode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public List<Integer> getTagIds() { return tagIds; }
}
