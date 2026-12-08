package com.studyworkspace.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.database.DbWork;
import com.studyworkspace.model.Document;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.Task;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.TagRepository;

public class TagService {
    private final TagRepository repository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;

    public TagService(TagRepository repository, ActivityRepository activityRepository, AppEventBus eventBus) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
    }

    public List<Tag> findAll() {
        return repository.findAll();
    }

    public int create(String name, String color) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new ValidationException("Tag name is required.");
        }
        int id = repository.create(value, color);
        activityRepository.log("tag", id, "created", "Created tag " + value);
        eventBus.publish(DataEvents.TAGS);
        return id;
    }

    public int createIfMissing(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            return 0;
        }
        for (Tag tag : findAll()) {
            if (tag.getName().toLowerCase(Locale.ROOT).equals(value.toLowerCase(Locale.ROOT))) {
                return tag.getId();
            }
        }
        return create(value, "#6366F1");
    }

    public void rename(int id, String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new ValidationException("Tag name is required.");
        }
        repository.rename(id, value);
        activityRepository.log("tag", id, "updated", "Renamed tag to " + value);
        eventBus.publish(DataEvents.TAGS);
    }

    public void setColor(int id, String color) {
        repository.setColor(id, color);
        eventBus.publish(DataEvents.TAGS);
    }

    public void delete(int id) {
        repository.delete(id);
        activityRepository.log("tag", id, "deleted", "Deleted tag #" + id);
        eventBus.publish(DataEvents.TAGS);
    }

    public int itemCount(int tagId) {
        return repository.itemCount(tagId);
    }

    public List<Tag> tagsForTask(int taskId) {
        return repository.findForTask(taskId);
    }

    public List<Tag> tagsForDocument(int documentId) {
        return repository.findForDocument(documentId);
    }

    public List<Tag> tagsForNote(int noteId) {
        return repository.findForNote(noteId);
    }

    public void setTaskTags(int taskId, List<Integer> tagIds) {
        DatabaseManager.get().inTransaction((DbWork<Void>) connection -> {
            repository.replaceTaskTags(connection, taskId, tagIds == null ? new ArrayList<Integer>() : tagIds);
            return null;
        });
        activityRepository.log("task", taskId, "tagged", "Updated task tags");
        eventBus.publish(DataEvents.TAGS);
        eventBus.publish(DataEvents.TASKS);
    }

    public void setDocumentTags(int documentId, List<Integer> tagIds) {
        DatabaseManager.get().inTransaction((DbWork<Void>) connection -> {
            repository.replaceDocumentTags(connection, documentId, tagIds == null ? new ArrayList<Integer>() : tagIds);
            return null;
        });
        activityRepository.log("document", documentId, "tagged", "Updated document tags");
        eventBus.publish(DataEvents.TAGS);
        eventBus.publish(DataEvents.DOCUMENTS);
    }

    public void setNoteTags(int noteId, List<Integer> tagIds) {
        DatabaseManager.get().inTransaction((DbWork<Void>) connection -> {
            repository.replaceNoteTags(connection, noteId, tagIds == null ? new ArrayList<Integer>() : tagIds);
            return null;
        });
        activityRepository.log("note", noteId, "tagged", "Updated note tags");
        eventBus.publish(DataEvents.TAGS);
        eventBus.publish(DataEvents.NOTES);
    }

    public void hydrateTasks(List<Task> tasks) {
        for (Task task : tasks) {
            task.getTags().clear();
            task.getTags().addAll(tagsForTask(task.getId()));
        }
    }

    public void hydrateDocuments(List<Document> documents) {
        for (Document document : documents) {
            document.getTags().clear();
            document.getTags().addAll(tagsForDocument(document.getId()));
        }
    }

    public void hydrateNotes(List<com.studyworkspace.model.Note> notes) {
        for (com.studyworkspace.model.Note note : notes) {
            note.getTags().clear();
            note.getTags().addAll(tagsForNote(note.getId()));
        }
    }
}
