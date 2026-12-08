package com.studyworkspace.controller;

import java.awt.Component;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import javax.swing.SwingWorker;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.model.Document;
import com.studyworkspace.model.Folder;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.model.Timetable;
import com.studyworkspace.model.TimetablePeriod;
import com.studyworkspace.service.ValidationException;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.dialogs.DetailAction;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.DocumentDetailDialog;
import com.studyworkspace.view.dialogs.DocumentDialog;
import com.studyworkspace.view.dialogs.DocumentRequest;
import com.studyworkspace.view.dialogs.FolderDialog;
import com.studyworkspace.view.dialogs.FolderPickerDialog;
import com.studyworkspace.view.dialogs.FolderRequest;
import com.studyworkspace.view.dialogs.GoalDialog;
import com.studyworkspace.view.dialogs.QuickTaskDialog;
import com.studyworkspace.view.dialogs.ScheduleDetailDialog;
import com.studyworkspace.view.dialogs.ScheduleDialog;
import com.studyworkspace.view.dialogs.ScheduleOccurrenceDialog;
import com.studyworkspace.view.dialogs.SubjectDialog;
import com.studyworkspace.view.dialogs.SubjectMergeDialog;
import com.studyworkspace.view.dialogs.TaskDetailDialog;
import com.studyworkspace.view.dialogs.TaskDialog;
import com.studyworkspace.view.dialogs.TimetableDialog;

public class ActionController {
    private final AppContext context;
    private final MainFrame frame;

    public ActionController(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
    }

    public void addSubject(Component parent) {
        Subject subject = SubjectDialog.open(parent, null);
        if (subject != null) {
            context.getSubjectService().save(subject);
            notify("Subject added");
        }
    }

    public void editSubject(Component parent, Subject subject) {
        Subject edited = SubjectDialog.open(parent, subject);
        if (edited != null) {
            context.getSubjectService().save(edited);
            notify("Subject updated");
        }
    }

    public void deleteSubject(Component parent, Subject subject) {
        int usage = context.getSubjectService().usageCount(subject.getId());
        String message = usage == 0 ? "Delete subject '" + subject.getName() + "'?"
                : "Subject '" + subject.getName() + "' is linked to " + usage
                + " items. They will be kept but unlinked. Continue?";
        if (Dialogs.confirm(parent, "Delete subject", message)) {
            context.getSubjectService().delete(subject.getId());
            notify("Subject deleted");
        }
    }

    public void mergeSubject(Component parent, Subject source) {
        Integer targetId = SubjectMergeDialog.open(parent, source, context.getSubjectService().findAll());
        if (targetId == null) {
            return;
        }
        String targetName = "subject #" + targetId;
        for (Subject subject : context.getSubjectService().findAll()) {
            if (subject.getId() == targetId.intValue()) {
                targetName = subject.getName();
                break;
            }
        }
        String message = "Move all records from '" + source.getName() + "' into '" + targetName
                + "' and delete '" + source.getName() + "'?";
        if (Dialogs.confirm(parent, "Merge subject", message)) {
            context.getSubjectService().merge(source.getId(), targetId.intValue());
            notify("Subjects merged");
        }
    }

    public void addSchedule(Component parent, LocalDate date) {
        Schedule schedule = ScheduleDialog.open(parent, null, date);
        if (schedule != null) {
            context.getScheduleService().save(schedule);
            notify("Schedule added");
        }
    }

    public void editSchedule(Component parent, Schedule schedule) {
        Schedule edited = ScheduleDialog.open(parent, schedule, null);
        if (edited != null) {
            context.getScheduleService().save(edited);
            notify("Schedule updated");
        }
    }

    public void manageTimetable(Component parent) {
        Timetable active = context.getTimetableService().findActive().orElse(null);
        Timetable edited = TimetableDialog.open(parent, active);
        if (edited != null) {
            context.getTimetableService().save(edited);
            notify(edited.isActive() ? "Timetable activated" : "Timetable saved");
        }
    }

    public void addTimetableClass(Component parent, LocalDate date) {
        Timetable active = context.getTimetableService().findActive().orElse(null);
        if (active == null) {
            active = new Timetable();
            active.setName("My timetable");
            active.setStartDate(LocalDate.now());
            active.setEndDate(LocalDate.now().plusMonths(4));
            active.setActive(true);
            context.getTimetableService().save(active);
        }
        Integer timetableId = Integer.valueOf(active.getId());
        List<TimetablePeriod> periods = active == null
                ? Collections.<TimetablePeriod>emptyList() : context.getTimetableService().periods(active.getId());
        Schedule schedule = ScheduleDialog.open(parent, null, date, timetableId, periods);
        if (schedule != null) {
            context.getScheduleService().save(schedule);
            notify("Class added");
        }
    }

    public void editTimetableClass(Component parent, Schedule schedule) {
        Integer timetableId = schedule.getTimetableId();
        List<TimetablePeriod> periods;
        if (timetableId == null) {
            Timetable active = context.getTimetableService().findActive().orElse(null);
            timetableId = active == null ? null : Integer.valueOf(active.getId());
        }
        periods = timetableId == null
                ? Collections.<TimetablePeriod>emptyList() : context.getTimetableService().periods(timetableId);
        Schedule edited = ScheduleDialog.open(parent, schedule, null, timetableId, periods);
        if (edited != null) {
            context.getScheduleService().save(edited);
            notify("Class updated");
        }
    }

    public void showScheduleDetail(Component parent, ScheduleOccurrence occurrence) {
        DetailAction action = ScheduleDetailDialog.open(parent, occurrence);
        if (action == null) {
            return;
        }
        switch (action) {
            case EDIT: {
                Schedule source = context.getScheduleService().findById(occurrence.getId());
                if (source != null && source.getTimetableId() != null) {
                    editTimetableClass(parent, source);
                } else {
                    editSchedule(parent, source);
                }
                break;
            }
            case DUPLICATE_OCCURRENCE:
                context.getScheduleService().duplicateOccurrenceToNextDay(occurrence.getId(),
                        occurrence.getOriginalStart());
                notify("Schedule duplicated to next day");
                break;
            case DELETE_SERIES:
                if (Dialogs.confirm(parent, "Delete schedule", "Delete this schedule and all of its repetitions?")) {
                    context.getScheduleService().delete(occurrence.getId());
                    notify("Schedule deleted");
                }
                break;
            case DELETE_OCCURRENCE:
                if (Dialogs.confirm(parent, "Delete occurrence", "Delete only this occurrence?")) {
                    context.getScheduleService().deleteOccurrence(occurrence.getId(), occurrence.getStart());
                    notify("Occurrence deleted");
                }
                break;
            case EDIT_OCCURRENCE: {
                ScheduleOccurrenceDialog.Result edit = ScheduleOccurrenceDialog.open(parent, occurrence);
                if (edit == null) {
                    break;
                }
                if (edit.isReset()) {
                    context.getScheduleService().clearOccurrence(occurrence.getId(), occurrence.getStart());
                    notify("Occurrence reset");
                } else {
                    context.getScheduleService().setOccurrenceDetails(occurrence.getId(), occurrence.getStart(),
                            edit.getStatus(), edit.getNotes());
                    notify("Occurrence updated");
                }
                break;
            }
            case TOGGLE_COMPLETE:
                context.getScheduleService().setOccurrenceStatus(occurrence.getId(), occurrence.getStart(),
                        occurrence.getStatus() == ScheduleStatus.COMPLETED ? ScheduleStatus.UPCOMING : ScheduleStatus.COMPLETED);
                notify("Schedule status updated");
                break;
            default:
                break;
        }
    }

    public void addTask(Component parent) {
        Task task = TaskDialog.open(parent, null, context.getTagService(), context.getReminderService(), context.getTaskService().findAll());
        if (task != null) {
            context.getTaskService().save(task);
            context.getTagService().setTaskTags(task.getId(), task.getTagIds());
            context.getReminderService().setForTask(task.getId(), task.getDueAt(), task.getRemindBeforeMinutes());
            notify("Task added");
        }
    }

    public Task addQuickTask(Component parent, boolean deadline) {
        Task task = QuickTaskDialog.open(parent, deadline);
        if (task == null) {
            return null;
        }
        Task saved = context.getTaskService().save(task);
        notify(deadline ? "Deadline added" : "Task added");
        return saved;
    }

    public void addSubtask(Component parent, Task parentTask) {
        Task task = TaskDialog.openSubtask(parent, parentTask, context.getTagService(), context.getReminderService(), context.getTaskService().findAll());
        if (task != null) {
            context.getTaskService().save(task);
            context.getTagService().setTaskTags(task.getId(), task.getTagIds());
            context.getReminderService().setForTask(task.getId(), task.getDueAt(), task.getRemindBeforeMinutes());
            notify("Subtask added");
        }
    }

    public void editTask(Component parent, Task task) {
        if (task.getDueAt() != null) {
            task.setRemindBeforeMinutes(context.getReminderService().leadForTask(task.getId()));
        }
        Task edited = TaskDialog.open(parent, task, context.getTagService(), context.getReminderService(), context.getTaskService().findAll());
        if (edited != null) {
            context.getTaskService().save(edited);
            context.getTagService().setTaskTags(edited.getId(), edited.getTagIds());
            context.getReminderService().setForTask(edited.getId(), edited.getDueAt(), edited.getRemindBeforeMinutes());
            notify("Task updated");
        }
    }

    public void showTaskDetail(Component parent, Task task) {
        DetailAction action = TaskDetailDialog.open(parent, task);
        if (action == null) {
            return;
        }
        switch (action) {
            case EDIT:
                editTask(parent, task);
                break;
            case ADD_SUBTASK:
                addSubtask(parent, task);
                break;
            case DELETE:
                if (Dialogs.confirm(parent, "Delete task", "Delete task '" + task.getTitle() + "'?")) {
                    context.getTaskService().delete(task.getId());
                    notify("Task deleted");
                }
                break;
            case TOGGLE_COMPLETE:
                context.getTaskService().setStatus(task.getId(),
                        task.getStatus() == TaskStatus.COMPLETED ? TaskStatus.NOT_STARTED : TaskStatus.COMPLETED);
                notify("Task status updated");
                break;
            default:
                break;
        }
    }

    public void toggleTask(Component parent, Task task) {
        try {
            context.getTaskService().toggleCompleted(task.getId());
            notify("Task status updated");
        } catch (ValidationException e) {
            Dialogs.error(parent, e.getMessage());
        }
    }

    public void deleteTask(Component parent, Task task) {
        if (!Dialogs.confirm(parent, "Delete task", "Delete task '" + task.getTitle() + "'?")) {
            return;
        }
        try {
            context.getTaskService().delete(task.getId());
            notify("Task deleted");
        } catch (Exception e) {
            Dialogs.error(parent, e.getMessage());
        }
    }

    public void addGoal(Component parent) {
        Goal goal = GoalDialog.open(parent, null, context.getTaskService().findAll());
        if (goal != null) {
            context.getGoalService().save(goal);
            notify("Goal added");
        }
    }

    public void editGoal(Component parent, Goal goal) {
        Goal edited = GoalDialog.open(parent, goal, context.getTaskService().findAll());
        if (edited != null) {
            context.getGoalService().save(edited);
            notify("Goal updated");
        }
    }

    public void deleteGoal(Component parent, Goal goal) {
        if (Dialogs.confirm(parent, "Delete goal", "Delete goal '" + goal.getName() + "'?")) {
            context.getGoalService().delete(goal.getId());
            notify("Goal deleted");
        }
    }

    public void addDocument(Component parent, Integer folderId) {
        List<Subject> subjects = context.getSubjectService().findAll();
        DocumentRequest request = DocumentDialog.open(parent, folderId, subjects, context.getTagService());
        if (request == null || request.getSource() == null) {
            return;
        }
        SwingWorker<Document, Void> worker = new SwingWorker<Document, Void>() {
            @Override protected Document doInBackground() throws Exception {
                return context.getDocumentService().add(request.getSource(), request.getFolderId(),
                        request.getSubjectId(), request.getMode(), request.getName());
            }
        };
        Dialogs.runWithProgress(parent, "Adding document…", worker, result -> {
            context.getTagService().setDocumentTags(result.getId(), request.getTagIds());
            notify("Document added");
        });
    }

    public void showDocumentDetail(Component parent, Document document) {
        DocumentDetailDialog.open(parent, document, context.getSubjectService().findAll());
    }

    public void renameDocument(Component parent, Document document) {
        String name = javax.swing.JOptionPane.showInputDialog(
                javax.swing.SwingUtilities.getWindowAncestor(parent), "Display name in library:",
                document.getName());
        if (name != null && !name.trim().isEmpty()) {
            context.getDocumentService().rename(document.getId(), name.trim());
            notify("Document renamed");
        }
    }

    public void deleteDocument(Component parent, Document document) {
        boolean canDeleteFile = document.getStorageMode() == com.studyworkspace.model.StorageMode.MANAGED;
        String message = canDeleteFile
                ? "Remove '" + document.getName() + "' from the library?\n\nChoose OK to also delete the managed copy from disk."
                : "Remove the library record for '" + document.getName() + "'? The original file will not be touched.";
        if (!Dialogs.confirm(parent, "Delete document", message)) {
            return;
        }
        try {
            context.getDocumentService().delete(document.getId(), canDeleteFile);
            notify("Document removed");
        } catch (Exception e) {
            Dialogs.error(parent, e.getMessage());
        }
    }

    public void moveDocument(Component parent, Document document) {
        FolderPickerDialog.Selection choice = FolderPickerDialog.open(parent, context.getFolderService().findAll(),
                document.getFolderId(), "Move document to folder");
        if (choice.confirmed) {
            context.getDocumentService().move(document.getId(), choice.folderId);
            notify("Document moved");
        }
    }

    public void createFolder(Component parent, Integer parentId) {
        FolderRequest request = FolderDialog.open(parent, null, context.getFolderService().findAll(), parentId);
        if (request != null) {
            context.getFolderService().create(request.getName(), request.getParentId());
            notify("Folder created");
        }
    }

    public void editFolder(Component parent, Folder folder) {
        FolderRequest request = FolderDialog.open(parent, folder, context.getFolderService().findAll(), folder.getParentId());
        if (request != null) {
            context.getFolderService().rename(folder.getId(), request.getName());
            if (!java.util.Objects.equals(request.getParentId(), folder.getParentId())) {
                context.getFolderService().move(folder.getId(), request.getParentId());
            }
            notify("Folder updated");
        }
    }

    public void deleteFolder(Component parent, Folder folder) {
        if (!Dialogs.confirm(parent, "Delete folder", "Delete folder '" + folder.getName() + "' and all its subfolders?\nDocuments will remain in the library but become unfiled.")) {
            return;
        }
        try {
            context.getFolderService().delete(folder.getId(), true);
            notify("Folder deleted");
        } catch (ValidationException e) {
            Dialogs.error(parent, e.getMessage());
        }
    }

    public void notify(String message) {
        frame.showNotification(message, false);
    }
}
