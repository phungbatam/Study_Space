package com.studyworkspace.service;

import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.database.DbWork;
import com.studyworkspace.model.Folder;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.FolderRepository;

public class FolderService {
    private final FolderRepository repository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public FolderService(FolderRepository repository, ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public List<Folder> findAll() {
        return repository.findAll();
    }

    public Folder findById(int id) {
        return repository.findById(id).orElseThrow(() -> new ValidationException("Folder not found."));
    }

    public Folder create(String name, Integer parentId) {
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("Folder name is required.");
        }
        Folder folder = new Folder();
        folder.setName(name);
        folder.setParentId(parentId);
        int id = repository.insert(folder);
        folder.setId(id);
        activityRepository.log("folder", id, "created", "Created folder " + folder.getName());
        eventBus.publish(DataEvents.FOLDERS);
        return folder;
    }

    public void rename(int id, String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("Folder name is required.");
        }
        Folder folder = findById(id);
        folder.setName(name);
        repository.update(folder);
        activityRepository.log("folder", id, "updated", "Renamed folder to " + folder.getName());
        eventBus.publish(DataEvents.FOLDERS);
    }

    public void move(int id, Integer newParentId) {
        if (newParentId != null && newParentId == id) {
            throw new ValidationException("A folder cannot be moved into itself.");
        }
        Folder folder = findById(id);
        if (newParentId != null) {
            List<Integer> descendants = DatabaseManager.get().inTransaction((DbWork<List<Integer>>) connection -> repository.descendantIds(connection, id));
            if (descendants.contains(newParentId)) {
                throw new ValidationException("A folder cannot be moved into its own subfolder.");
            }
        }
        folder.setParentId(newParentId);
        repository.update(folder);
        activityRepository.log("folder", id, "updated", "Moved folder " + folder.getName());
        eventBus.publish(DataEvents.FOLDERS);
    }

    public void delete(int id, boolean recursive) {
        Folder folder = findById(id);
        List<Integer> childIds;
        if (recursive) {
            childIds = DatabaseManager.get().inTransaction((DbWork<List<Integer>>) connection -> repository.descendantIds(connection, id));
        } else {
            childIds = java.util.Collections.singletonList(id);
            boolean hasChildren = findAll().stream().anyMatch(item -> id == item.getId() || Integer.valueOf(id).equals(item.getParentId()));
            if (hasChildren && childIds.size() == 1) {
                boolean hasDocs = folder.getDirectDocumentCount() > 0;
                boolean hasSubfolders = findAll().stream().anyMatch(item -> Integer.valueOf(id).equals(item.getParentId()));
                if (hasDocs || hasSubfolders) {
                    throw new ValidationException("Folder is not empty. Choose recursive delete to remove the whole tree.");
                }
            }
        }
        DatabaseManager.get().inTransaction(connection -> {
            for (Integer childId : childIds) {
                repository.delete(connection, childId);
            }
        });
        activityRepository.log("folder", id, "deleted", "Deleted folder " + folder.getName());
        eventBus.publish(DataEvents.FOLDERS);
        eventBus.publish(DataEvents.DOCUMENTS);
    }
}
