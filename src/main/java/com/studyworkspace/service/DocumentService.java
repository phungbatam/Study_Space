package com.studyworkspace.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.database.DbWork;
import com.studyworkspace.model.Document;
import com.studyworkspace.model.StorageMode;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.DocumentRepository;
import com.studyworkspace.repository.FolderRepository;
import com.studyworkspace.utils.FileUtils;

public class DocumentService {
    private final DocumentRepository repository;
    private final FolderRepository folderRepository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;
    private final TagService tagService;

    public DocumentService(DocumentRepository repository, FolderRepository folderRepository,
                           ActivityRepository activityRepository, AppEventBus eventBus, TagService tagService) {
        this.repository = repository;
        this.folderRepository = folderRepository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
        this.tagService = tagService;
    }

    public List<Document> findAll() {
        List<Document> documents = repository.findAll();
        for (Document document : documents) {
            document.setMissing(!Files.exists(Paths.get(document.getFilePath())));
        }
        tagService.hydrateDocuments(documents);
        return documents;
    }

    public List<Document> findByFolder(Integer folderId) {
        List<Document> documents = repository.findByFolder(folderId);
        for (Document document : documents) {
            document.setMissing(!Files.exists(Paths.get(document.getFilePath())));
        }
        tagService.hydrateDocuments(documents);
        return documents;
    }

    public Document add(Path source, Integer folderId, Integer subjectId, StorageMode mode, String displayName) throws IOException {
        if (source == null || !Files.isRegularFile(source)) {
            throw new ValidationException("Selected file does not exist.");
        }
        Document document = new Document();
        Path storedPath = source.toAbsolutePath().normalize();
        if (mode == StorageMode.MANAGED) {
            storedPath = FileUtils.copyToDirectory(source, AppConfig.getStorageDir());
        }
        String name = displayName == null || displayName.trim().isEmpty() ? storedPath.getFileName().toString() : displayName.trim();
        document.setName(name);
        document.setFolderId(folderId);
        document.setSubjectId(subjectId);
        document.setStorageMode(mode);
        document.setFilePath(storedPath.toString());
        document.setFormat(FileUtils.extension(storedPath.getFileName().toString()));
        document.setFileSize(Files.size(storedPath));
        int id = repository.insert(document);
        document.setId(id);
        activityRepository.log("document", id, "created", "Added document " + document.getName());
        eventBus.publish(DataEvents.DOCUMENTS);
        return document;
    }

    public void rename(int id, String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("Document name is required.");
        }
        Document document = repository.findById(id).orElseThrow(() -> new ValidationException("Document not found."));
        document.setName(name.trim());
        repository.update(document);
        activityRepository.log("document", id, "updated", "Renamed document to " + document.getName());
        eventBus.publish(DataEvents.DOCUMENTS);
    }

    public void move(int id, Integer folderId) {
        Document document = repository.findById(id).orElseThrow(() -> new ValidationException("Document not found."));
        document.setFolderId(folderId);
        repository.update(document);
        activityRepository.log("document", id, "updated", "Moved document to folder #" + folderId);
        eventBus.publish(DataEvents.DOCUMENTS);
    }

    public void updateNotes(int id, String notes) {
        Document document = repository.findById(id).orElseThrow(() -> new ValidationException("Document not found."));
        document.setNotes(notes == null ? "" : notes);
        repository.update(document);
        eventBus.publish(DataEvents.DOCUMENTS);
    }

    public void delete(int id, boolean deletePhysicalFile) throws IOException {
        Document document = repository.findById(id).orElseThrow(() -> new ValidationException("Document not found."));
        Path path = Paths.get(document.getFilePath());
        if (deletePhysicalFile) {
            if (document.getStorageMode() != StorageMode.MANAGED) {
                throw new ValidationException("Original files in reference mode are never deleted by this application.");
            }
            if (Files.exists(path)) {
                Files.delete(path);
            }
        }
        repository.delete(id);
        activityRepository.log("document", id, "deleted", "Removed document record " + document.getName());
        eventBus.publish(DataEvents.DOCUMENTS);
    }

    public void open(Document document) throws IOException {
        FileUtils.open(Paths.get(document.getFilePath()));
        activityRepository.log("document", document.getId(), "opened", "Opened " + document.getName());
    }

    public int missingCount() {
        int count = 0;
        for (Document document : findAll()) {
            if (document.isMissing()) {
                count++;
            }
        }
        return count;
    }

    public long librarySize() {
        try {
            return FileUtils.directorySize(AppConfig.getStorageDir());
        } catch (IOException e) {
            return 0;
        }
    }

    public List<Document> search(String keyword, String format, Integer subjectId, Integer folderId, boolean includeSubfolders) {
        List<Document> all = folderId == null ? findAll() : findByFolder(folderId);
        if (includeSubfolders && folderId != null) {
            all = findAll();
        }
        List<Integer> treeIds = new ArrayList<Integer>();
        if (includeSubfolders && folderId != null) {
            treeIds = DatabaseManager.get().inTransaction(
                    (DbWork<List<Integer>>) connection -> folderRepository.descendantIds(connection, folderId));
        }
        List<Document> result = new ArrayList<Document>();
        String normalizedKeyword = keyword == null ? "" : keyword.toLowerCase().trim();
        for (Document document : all) {
            if (!normalizedKeyword.isEmpty() && !document.getName().toLowerCase().contains(normalizedKeyword)
                    && !document.getFilePath().toLowerCase().contains(normalizedKeyword)
                    && !tagNames(document).contains(normalizedKeyword)) {
                continue;
            }
            if (format != null && !format.isEmpty() && !document.getFormat().equalsIgnoreCase(format)) {
                continue;
            }
            if (subjectId != null && !subjectId.equals(document.getSubjectId())) {
                continue;
            }
            if (includeSubfolders && folderId != null && !isInFolderTree(document, treeIds)) {
                continue;
            }
            result.add(document);
        }
        return result;
    }

    private String tagNames(Document document) {
        StringBuilder builder = new StringBuilder();
        for (com.studyworkspace.model.Tag tag : document.getTags()) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(tag.getName().toLowerCase(java.util.Locale.ROOT));
        }
        return builder.toString();
    }

    private boolean isInFolderTree(Document document, List<Integer> treeIds) {
        return document.getFolderId() != null && treeIds.contains(document.getFolderId());
    }
}
