package com.studyworkspace.service;

import java.util.List;

import com.studyworkspace.app.AppEventBus;
import com.studyworkspace.model.Note;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.NoteRepository;

public class NoteService {
    private final NoteRepository repository;
    private final ActivityRepository activityRepository;
    private final AppEventBus eventBus;
    private final TagService tagService;

    public NoteService(NoteRepository repository, ActivityRepository activityRepository, AppEventBus eventBus, TagService tagService) {
        this.repository = repository;
        this.activityRepository = activityRepository;
        this.eventBus = eventBus;
        this.tagService = tagService;
    }

    public List<Note> findAll(String query, Integer subjectId) {
        List<Note> notes = repository.findAll(query, subjectId);
        if (tagService != null) tagService.hydrateNotes(notes);
        return notes;
    }

    public Note findById(int id) {
        Note note = repository.findById(id).orElseThrow(() -> new ValidationException("Note not found."));
        if (tagService != null) {
            java.util.List<Note> one = new java.util.ArrayList<Note>();
            one.add(note);
            tagService.hydrateNotes(one);
        }
        return note;
    }

    public Note save(Note note) {
        if (note.getTitle().trim().isEmpty() && note.getContent().trim().isEmpty()) {
            throw new ValidationException("Note title or content is required.");
        }
        if (note.getTitle().trim().isEmpty()) {
            String c = note.getContent().trim();
            note.setTitle(c.length() > 40 ? c.substring(0, 40) + "..." : c);
        }
        if (note.getId() == 0) {
            int id = repository.insert(note);
            note.setId(id);
            activityRepository.log("note", id, "created", "Created note " + note.getTitle());
        } else {
            repository.update(note);
            activityRepository.log("note", note.getId(), "updated", "Updated note " + note.getTitle());
        }
        if (tagService != null) {
            java.util.List<Integer> tagIds = new java.util.ArrayList<Integer>();
            for (com.studyworkspace.model.Tag t : note.getTags()) tagIds.add(Integer.valueOf(t.getId()));
            tagService.setNoteTags(note.getId(), tagIds);
        }
        eventBus.publish(DataEvents.NOTES);
        return note;
    }

    public void delete(int id) {
        repository.delete(id);
        activityRepository.log("note", id, "deleted", "Deleted note #" + id);
        eventBus.publish(DataEvents.NOTES);
    }

    public void togglePinned(Note note) {
        note.setPinned(!note.isPinned());
        repository.update(note);
        eventBus.publish(DataEvents.NOTES);
    }
}
