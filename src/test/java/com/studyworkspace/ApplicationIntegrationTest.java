package com.studyworkspace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JPanel;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.i18n.Messages;
import com.studyworkspace.repository.NotificationJobRepository;
import com.studyworkspace.model.ActivityLog;
import com.studyworkspace.model.AdvancedStats;
import com.studyworkspace.model.DashboardLayout;
import com.studyworkspace.model.DashboardStats;
import com.studyworkspace.model.DashboardWidget;
import com.studyworkspace.model.Document;
import com.studyworkspace.model.Folder;
import com.studyworkspace.model.DailyPlan;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.GoalStatus;
import com.studyworkspace.model.NotificationEntityType;
import com.studyworkspace.model.NotificationJob;
import com.studyworkspace.model.NotificationKind;
import com.studyworkspace.model.NotificationStatus;
import com.studyworkspace.model.PomodoroMode;
import com.studyworkspace.model.PomodoroSession;
import com.studyworkspace.model.Priority;
import com.studyworkspace.model.RecurrenceType;
import com.studyworkspace.model.Reminder;
import com.studyworkspace.model.ReminderReference;
import com.studyworkspace.model.ReminderStatus;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleException;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.SeriesEditMode;
import com.studyworkspace.model.StorageMode;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.TagStat;
import com.studyworkspace.model.Timetable;
import com.studyworkspace.model.TimetablePeriod;
import com.studyworkspace.service.DashboardLayoutService;
import com.studyworkspace.service.MusicService;
import com.studyworkspace.service.SecurityService;
import com.studyworkspace.service.ValidationException;
import com.studyworkspace.service.YouTubeAudioPlayer;
import com.studyworkspace.service.YouTubeSearchService;
import com.studyworkspace.service.YouTubeSearchService.Video;
import com.studyworkspace.service.update.VersionInfo;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.dialogs.FormDialog;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ApplicationIntegrationTest {
    private AppContext context;
    private Path tempDir;

    @BeforeAll
    void setUp() throws Exception {
        tempDir = Files.createTempDirectory("studyspace-test");
        System.setProperty("user.home", tempDir.toString());
        System.setProperty("studyspace.db", tempDir.resolve("test.db").toString());
        context = new AppContext();
    }

    @Test
    void createsSchemaAndPersistsCrudEntities() throws Exception {
        Subject subject = new Subject();
        subject.setName("Mathematics");
        subject.setColor("#4F46E5");
        context.getSubjectService().save(subject);
        assertTrue(context.getSubjectService().findAll().stream().anyMatch(s -> s.getName().equals("Mathematics")));

        Task task = new Task();
        task.setTitle("Exercise 1");
        task.setSubjectId(subject.getId());
        task.setDueAt(LocalDateTime.now().plusDays(1));
        context.getTaskService().save(task);
        assertTrue(context.getTaskService().findAll().stream().anyMatch(t -> t.getTitle().equals("Exercise 1")));

        context.getTaskService().setStatus(task.getId(), TaskStatus.COMPLETED);
        assertEquals(TaskStatus.COMPLETED,
                context.getTaskService().findAll().stream().filter(t -> t.getId() == task.getId()).findFirst().get().getStatus());

        Folder folder = context.getFolderService().create("Notes", null);
        Path source = tempDir.resolve("lecture.txt");
        Files.write(source, "lecture".getBytes("UTF-8"));
        Document document = context.getDocumentService().add(source, folder.getId(), subject.getId(),
                StorageMode.REFERENCE, "Lecture");
        assertEquals("Lecture", document.getName());
        assertFalse(document.isMissing());
        context.getDocumentService().delete(document.getId(), false);
        assertTrue(Files.exists(source), "reference mode must never delete the original file");

        Goal goal = new Goal();
        goal.setName("Finish chapter 2");
        goal.getTaskIds().add(task.getId());
        context.getGoalService().save(goal);
        assertEquals(1, context.getGoalService().findAll().stream()
                .filter(g -> g.getId() == goal.getId()).findFirst().get().getTaskIds().size());
    }

    @Test
    void deletingFolderRemovesSubfoldersAndLeavesDocumentsUnfiled() throws Exception {
        Folder parent = context.getFolderService().create("Delete me", null);
        Folder child = context.getFolderService().create("Delete me child", parent.getId());
        Path source = tempDir.resolve("unfiled.txt");
        Files.write(source, "unfiled".getBytes("UTF-8"));
        Document document = context.getDocumentService().add(source, child.getId(), null,
                StorageMode.REFERENCE, "Unfiled lecture");

        context.getFolderService().delete(parent.getId(), true);

        assertFalse(context.getFolderService().findAll().stream()
                .anyMatch(folder -> folder.getId() == parent.getId() || folder.getId() == child.getId()));
        Document reloaded = context.getDocumentService().findAll().stream()
                .filter(item -> item.getId() == document.getId()).findFirst().get();
        assertNull(reloaded.getFolderId());
        assertTrue(Files.exists(source), "deleting a folder must never delete the referenced file");
    }

    @Test
    void recurringScheduleExpandsAndCompletionCreatesStudySession() {
        LocalDateTime firstStart = LocalDateTime.now().plusHours(2).withMinute(0).withSecond(0).withNano(0);
        Schedule schedule = new Schedule();
        schedule.setTitle("Weekly review");
        schedule.setStart(firstStart);
        schedule.setEnd(firstStart.plusMinutes(90));
        schedule.setRecurrence(RecurrenceType.WEEKLY);
        context.getScheduleService().save(schedule);

        java.util.List<ScheduleOccurrence> occurrences = context.getScheduleService().occurrencesBetween(
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(28));
        assertTrue(occurrences.size() >= 3, "weekly series should produce multiple occurrences");

        ScheduleOccurrence first = occurrences.get(0);
        assertEquals(ScheduleStatus.UPCOMING, first.getStatus());
        context.getScheduleService().setOccurrenceStatus(first.getId(), first.getStart(), ScheduleStatus.COMPLETED);
        assertEquals(90, context.getStatisticsService().dashboard().getStudyMinutesToday());
        context.getScheduleService().setOccurrenceStatus(first.getId(), first.getStart(), ScheduleStatus.UPCOMING);
        assertEquals(0, context.getStatisticsService().dashboard().getStudyMinutesToday());
    }

    @Test
    void backsUpAndRestoresDatabase() throws Exception {
        Subject subject = new Subject();
        subject.setName("Before backup");
        context.getSubjectService().save(subject);
        Path backup = context.getSettingsService().backup();
        assertTrue(Files.exists(backup));

        subject.setName("After backup");
        context.getSubjectService().save(subject);
        context.getSettingsService().restore(backup);

        assertTrue(context.getSubjectService().findAll().stream()
                .anyMatch(item -> item.getId() == subject.getId() && item.getName().equals("Before backup")));

        assertTrue(context.getSettingsService().backups().contains(backup));
        context.getSettingsService().deleteBackup(backup);
        assertFalse(Files.exists(backup));
        assertFalse(context.getSettingsService().backups().contains(backup));
    }

    @Test
    void deletesAndClearsRecentActivityHistory() {
        Subject subject = new Subject();
        subject.setName("Activity test");
        context.getSubjectService().save(subject);

        java.util.List<ActivityLog> updates = context.getStatisticsService().dashboard().getRecentUpdates();
        assertFalse(updates.isEmpty());
        int before = updates.size();
        ActivityLog newest = updates.get(0);

        context.getStatisticsService().deleteActivity(newest.getId());
        assertEquals(before - 1, context.getStatisticsService().dashboard().getRecentUpdates().size());

        context.getStatisticsService().clearActivityHistory();
        assertTrue(context.getStatisticsService().dashboard().getRecentUpdates().isEmpty());
    }

    @Test
    void detectsMissingLinkedFiles() throws Exception {
        Path file = tempDir.resolve("missing.docx");
        Files.write(file, "data".getBytes("UTF-8"));
        Document document = context.getDocumentService().add(file, null, null, StorageMode.REFERENCE, "Missing test");
        Files.delete(file);
        assertTrue(context.getDocumentService().findAll().stream()
                .filter(d -> d.getId() == document.getId()).findFirst().get().isMissing());
    }

    @Test
    void tagsAreSharedBetweenTasksAndDocuments() throws Exception {
        String name = "Tag-" + System.nanoTime();
        int tagId = context.getTagService().createIfMissing(name);

        Task task = new Task();
        task.setTitle("Tagged task");
        context.getTaskService().save(task);
        context.getTagService().setTaskTags(task.getId(), Collections.singletonList(tagId));

        Path source = tempDir.resolve("tagged.txt");
        Files.write(source, "tagged".getBytes("UTF-8"));
        Document document = context.getDocumentService().add(source, null, null, StorageMode.REFERENCE, "Tagged doc");
        context.getTagService().setDocumentTags(document.getId(), Collections.singletonList(tagId));

        List<Tag> taskTags = context.getTagService().tagsForTask(task.getId());
        List<Tag> documentTags = context.getTagService().tagsForDocument(document.getId());
        assertEquals(1, taskTags.size());
        assertEquals(1, documentTags.size());
        assertEquals(name, taskTags.get(0).getName());
        assertEquals(name, documentTags.get(0).getName());
        assertEquals(tagId, taskTags.get(0).getId());
    }

    @Test
    void pomodoroFocusSessionFeedsAdvancedStats() {
        Subject subject = new Subject();
        subject.setName("Pomodoro subject");
        context.getSubjectService().save(subject);
        Task task = new Task();
        task.setTitle("Pomodoro task");
        task.setSubjectId(subject.getId());
        context.getTaskService().save(task);

        LocalDateTime end = LocalDateTime.now().withNano(0);
        PomodoroSession session = context.getPomodoroService().complete(
                end.minusMinutes(25), end, subject.getId(), task.getId(), PomodoroMode.FOCUS, "Test focus");

        assertEquals(25, session.getDurationMinutes());
        assertTrue(context.getPomodoroService().recent(50).stream()
                .anyMatch(item -> item.getId() == session.getId()));
        AdvancedStats stats = context.getAdvancedStatsService().report(7);
        assertTrue(stats.getTotalStudyMinutes() >= 25);
        assertTrue(stats.getSubjects().stream().anyMatch(item -> item.getSubjectId() == subject.getId()
                && item.getTotalMinutes() >= 25));
    }

    @Test
    void deletingFocusSessionRemovesLinkedStudyTime() {
        LocalDateTime end = LocalDateTime.now().withNano(0);
        long before = context.getAdvancedStatsService().report(7).getTotalStudyMinutes();

        PomodoroSession session = context.getPomodoroService().complete(
                end.minusMinutes(25), end, null, null, PomodoroMode.FOCUS, "Delete me");
        assertEquals(before + 25, context.getAdvancedStatsService().report(7).getTotalStudyMinutes());

        context.getPomodoroService().deleteSession(session.getId());

        assertFalse(context.getPomodoroService().recent(100).stream()
                .anyMatch(item -> item.getId() == session.getId()));
        assertEquals(before, context.getAdvancedStatsService().report(7).getTotalStudyMinutes());
    }

    @Test
    void focusCountdownAndDailyGoalSettingsArePersisted() {
        context.getSettingsService().set("focus.dailyGoalMinutes", "150");
        context.getSettingsService().set("focus.countdownMinutes", "12");

        assertEquals(150, context.getPomodoroService().dailyGoalMinutes());
        assertEquals(12, context.getPomodoroService().countdownMinutes());
        assertEquals("150", context.getSettingsService().get("focus.dailyGoalMinutes", null));
        assertEquals("12", context.getSettingsService().get("focus.countdownMinutes", null));
    }

    @Test
    void deadlineRemindersCanBeSnoozedAndDismissed() {
        Task task = new Task();
        task.setTitle("Reminder task");
        task.setDueAt(LocalDateTime.now().plusHours(2));
        context.getTaskService().save(task);

        context.getReminderService().setForTask(task.getId(), task.getDueAt(), 30);
        assertEquals(Integer.valueOf(30), context.getReminderService().leadForTask(task.getId()));

        Reminder reminder = context.getReminderService().all(100).stream()
                .filter(item -> item.getTaskId() == task.getId()).findFirst().get();
        context.getReminderService().snooze(reminder.getId(), 15);
        Reminder snoozed = context.getReminderService().all(100).stream()
                .filter(item -> item.getId() == reminder.getId()).findFirst().get();
        assertEquals(ReminderStatus.SNOOZED, snoozed.getStatus());

        context.getReminderService().dismiss(reminder.getId());
        Reminder dismissed = context.getReminderService().all(100).stream()
                .filter(item -> item.getId() == reminder.getId()).findFirst().get();
        assertEquals(ReminderStatus.DISMISSED, dismissed.getStatus());
    }

    @Test
    void tagsCanBeRenamedRecoloredAndDeleted() {
        String name = "Tag-" + System.nanoTime();
        int tagId = context.getTagService().create(name, "#111111");
        Task task = new Task();
        task.setTitle("Tagged task");
        context.getTaskService().save(task);
        context.getTagService().setTaskTags(task.getId(), Collections.singletonList(Integer.valueOf(tagId)));

        assertEquals(1, context.getTagService().itemCount(tagId));
        context.getTagService().rename(tagId, name + "-renamed");
        context.getTagService().setColor(tagId, "#222222");

        Tag updated = context.getTagService().findAll().stream()
                .filter(item -> item.getId() == tagId).findFirst().get();
        assertEquals(name + "-renamed", updated.getName());
        assertEquals("#222222", updated.getColor());

        context.getTagService().delete(tagId);
        assertFalse(context.getTagService().findAll().stream().anyMatch(item -> item.getId() == tagId));
        assertTrue(context.getTagService().tagsForTask(task.getId()).isEmpty());
    }

    @Test
    void completingRecurringTaskCreatesNextOccurrenceAndCopiesTags() {
        String name = "Recurring-" + System.nanoTime();
        int tagId = context.getTagService().create(name, "#6366F1");
        LocalDateTime due = LocalDateTime.now().plusDays(1).withMinute(0).withSecond(0).withNano(0);
        Task task = new Task();
        task.setTitle("Weekly review " + name);
        task.setDueAt(due);
        task.setRecurrence(RecurrenceType.WEEKLY);
        task.setInterval(1);
        context.getTaskService().save(task);
        context.getTagService().setTaskTags(task.getId(), Collections.singletonList(Integer.valueOf(tagId)));

        int before = context.getTaskService().findAll().size();
        context.getTaskService().setStatus(task.getId(), TaskStatus.COMPLETED);

        List<Task> after = context.getTaskService().findAll();
        assertEquals(before + 1, after.size());
        Task next = after.stream()
                .filter(item -> item.getId() != task.getId() && item.getTitle().equals(task.getTitle()))
                .findFirst().get();
        assertEquals(due.plusWeeks(1), next.getDueAt());
        assertEquals(TaskStatus.NOT_STARTED, next.getStatus());
        assertEquals(RecurrenceType.WEEKLY, next.getRecurrence());
        assertEquals(1, context.getTagService().tagsForTask(next.getId()).size());

        context.getTaskService().setStatus(task.getId(), TaskStatus.COMPLETED);
        assertEquals(before + 1, context.getTaskService().findAll().size());
        context.getTagService().delete(tagId);
    }

    @Test
    void duplicateTaskCopiesFieldsTagsAndReminderButResetsProgress() {
        String name = "Duplicate-" + System.nanoTime();
        int tagId = context.getTagService().create(name, "#6366F1");
        LocalDateTime due = LocalDateTime.now().plusDays(4).withMinute(0).withSecond(0).withNano(0);
        Task task = new Task();
        task.setTitle(name);
        task.setDescription("Description");
        task.setNotes("Notes");
        task.setPriority(Priority.HIGH);
        task.setDueAt(due);
        task.setPlanDate(due.toLocalDate());
        task.setStartAt(due.minusHours(1));
        task.setRecurrence(RecurrenceType.WEEKLY);
        task.setInterval(2);
        task.setCustomDays("MO,WE");
        task.setRecurrenceEnd(due.toLocalDate().plusMonths(1));
        task.setRemindBeforeMinutes(Integer.valueOf(30));
        task.setReminderLeadMinutes(Integer.valueOf(45));
        task.setReminderReference(ReminderReference.START);
        context.getTaskService().save(task);
        context.getTagService().setTaskTags(task.getId(), Collections.singletonList(Integer.valueOf(tagId)));
        context.getReminderService().setForTask(task.getId(), due, Integer.valueOf(45));
        context.getTaskService().setStatus(task.getId(), TaskStatus.COMPLETED);

        Task copy = context.getTaskService().duplicate(task.getId());

        assertTrue(copy.getId() != task.getId());
        assertEquals(task.getTitle(), copy.getTitle());
        assertEquals(task.getDescription(), copy.getDescription());
        assertEquals(task.getNotes(), copy.getNotes());
        assertEquals(task.getPriority(), copy.getPriority());
        assertEquals(task.getDueAt(), copy.getDueAt());
        assertEquals(task.getPlanDate(), copy.getPlanDate());
        assertEquals(task.getStartAt(), copy.getStartAt());
        assertEquals(task.getRecurrence(), copy.getRecurrence());
        assertEquals(task.getInterval(), copy.getInterval());
        assertEquals(task.getCustomDays(), copy.getCustomDays());
        assertEquals(task.getRecurrenceEnd(), copy.getRecurrenceEnd());
        assertEquals(task.getReminderLeadMinutes(), copy.getReminderLeadMinutes());
        assertEquals(task.getReminderReference(), copy.getReminderReference());
        assertEquals(TaskStatus.NOT_STARTED, copy.getStatus());
        assertNull(copy.getCompletedAt());
        assertNotNull(copy.getCreatedAt());
        assertEquals(1, context.getTagService().tagsForTask(copy.getId()).size());
        assertEquals(Integer.valueOf(45), context.getReminderService().leadForTask(copy.getId()));

        for (Task item : context.getTaskService().findAll()) {
            if (item.getTitle().equals(name)) {
                context.getTaskService().delete(item.getId());
            }
        }
        context.getTagService().delete(tagId);
    }

    @Test
    void backupAutomationSettingsArePersisted() {
        context.getSettingsService().set("backup.autoOnExit", "true");
        context.getSettingsService().set("backup.retentionCount", "3");

        assertTrue(context.getSettingsService().autoBackupOnExit());
        assertEquals(3, context.getSettingsService().backupRetentionCount());
        assertEquals("true", context.getSettingsService().get("backup.autoOnExit", null));
        assertEquals("3", context.getSettingsService().get("backup.retentionCount", null));
    }

    @Test
    void backupPrunesManagedBackupsAfterCreatingNewOne() throws Exception {
        Path directory = AppConfig.getBackupDir();
        Files.createDirectories(directory);
        for (Path existing : context.getSettingsService().backups()) {
            String name = existing.getFileName().toString();
            if (name.startsWith("studyspace-") && name.endsWith(".db")) {
                Files.deleteIfExists(existing);
            }
        }

        Path first = directory.resolve("studyspace-20200101-000001.db");
        Path second = directory.resolve("studyspace-20200101-000002.db");
        Files.createFile(first);
        Files.createFile(second);
        Files.createFile(directory.resolve("studyspace-20200101-000003.db"));
        Files.createFile(directory.resolve("studyspace-20200101-000004.db"));
        context.getSettingsService().set("backup.retentionCount", "2");

        Path created = context.getSettingsService().backup();
        int managed = 0;
        for (Path path : context.getSettingsService().backups()) {
            String name = path.getFileName().toString();
            if (name.startsWith("studyspace-") && name.endsWith(".db")) {
                managed++;
            }
        }

        assertEquals(2, managed);
        assertTrue(Files.exists(created));
        assertFalse(Files.exists(first));
        assertFalse(Files.exists(second));
    }

    @Test
    void tagStatsIncludeTaskAndDocumentBreakdown() throws Exception {
        String name = "Breakdown-" + System.nanoTime();
        int tagId = context.getTagService().create(name, "#0EA5E9");

        Task task = new Task();
        task.setTitle("Breakdown task");
        context.getTaskService().save(task);
        context.getTagService().setTaskTags(task.getId(), Collections.singletonList(Integer.valueOf(tagId)));

        Path source = tempDir.resolve("breakdown-" + System.nanoTime() + ".txt");
        Files.write(source, "breakdown".getBytes("UTF-8"));
        Document document = context.getDocumentService().add(source, null, null, StorageMode.REFERENCE, "Breakdown doc");
        context.getTagService().setDocumentTags(document.getId(), Collections.singletonList(Integer.valueOf(tagId)));

        TagStat stat = context.getAdvancedStatsService().report(365).getTags().stream()
                .filter(item -> item.getTagId() == tagId).findFirst().get();
        assertEquals(1, stat.getTaskCount());
        assertEquals(1, stat.getDocumentCount());
        assertEquals(2, stat.getItems());

        context.getTagService().delete(tagId);
    }

    @Test
    void taskSavedAsCompletedPersistsCompletedAt() {
        Task task = new Task();
        task.setTitle("Completed on insert");
        task.setStatus(TaskStatus.COMPLETED);
        context.getTaskService().save(task);

        Task reloaded = context.getTaskService().findAll().stream()
                .filter(item -> item.getId() == task.getId()).findFirst().get();
        assertEquals(TaskStatus.COMPLETED, reloaded.getStatus());
        assertTrue(reloaded.getCompletedAt() != null);
    }

    @Test
    void recurringTaskCopiesReminderLead() throws Exception {
        String name = "Reminder recurrence " + System.nanoTime();
        LocalDateTime due = LocalDateTime.now().plusDays(2).withMinute(0).withSecond(0).withNano(0);
        Task task = new Task();
        task.setTitle(name);
        task.setDueAt(due);
        task.setRecurrence(RecurrenceType.DAILY);
        task.setInterval(1);
        task.setRemindBeforeMinutes(Integer.valueOf(45));
        context.getTaskService().save(task);
        context.getReminderService().setForTask(task.getId(), due, Integer.valueOf(45));

        context.getTaskService().setStatus(task.getId(), TaskStatus.COMPLETED);

        Task next = context.getTaskService().findAll().stream()
                .filter(item -> item.getId() != task.getId() && item.getTitle().equals(name))
                .findFirst().get();
        assertEquals(due.plusDays(1), next.getDueAt());
        assertEquals(Integer.valueOf(45), context.getReminderService().leadForTask(next.getId()));
    }

    @Test
    void scheduleOccurrenceNotesOverridePersistsAndCanBeCleared() {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withMinute(0).withSecond(0).withNano(0);
        Schedule schedule = new Schedule();
        schedule.setTitle("Notes override " + System.nanoTime());
        schedule.setStart(start);
        schedule.setEnd(start.plusMinutes(60));
        schedule.setNotes("Series note");
        context.getScheduleService().save(schedule);

        context.getScheduleService().setOccurrenceDetails(schedule.getId(), start,
                ScheduleStatus.IN_PROGRESS, "Occurrence note");
        ScheduleOccurrence edited = context.getScheduleService().occurrencesBetween(
                start.minusDays(1), start.plusDays(1)).get(0);
        assertEquals(ScheduleStatus.IN_PROGRESS, edited.getStatus());
        assertEquals("Occurrence note", edited.getNotes());

        context.getScheduleService().setOccurrenceStatus(schedule.getId(), start, ScheduleStatus.COMPLETED);
        ScheduleOccurrence toggled = context.getScheduleService().occurrencesBetween(
                start.minusDays(1), start.plusDays(1)).get(0);
        assertEquals(ScheduleStatus.COMPLETED, toggled.getStatus());
        assertEquals("Occurrence note", toggled.getNotes());

        context.getScheduleService().clearOccurrence(schedule.getId(), start);
        ScheduleOccurrence reset = context.getScheduleService().occurrencesBetween(
                start.minusDays(1), start.plusDays(1)).get(0);
        assertEquals(ScheduleStatus.UPCOMING, reset.getStatus());
        assertEquals("Series note", reset.getNotes());
    }

    @Test
    void duplicateScheduleOccurrenceCreatesIndependentNextDayCopy() {
        String suffix = String.valueOf(System.nanoTime());
        LocalDateTime start = LocalDate.now().plusDays(6).atTime(9, 0);
        Schedule schedule = new Schedule();
        schedule.setTitle("Lab " + suffix);
        schedule.setDescription("Original description");
        schedule.setNotes("Series note");
        schedule.setStart(start);
        schedule.setEnd(start.plusMinutes(90));
        schedule.setRecurrence(RecurrenceType.WEEKLY);
        schedule.setPriority(Priority.HIGH);
        schedule.setColor("#123456");
        schedule.setRoom("B-101");
        schedule.setTeacher("Ms. Lan");
        context.getScheduleService().save(schedule);

        ScheduleException override = new ScheduleException();
        override.setOverrideTitle("Moved lab " + suffix);
        override.setOverrideDescription("Moved description");
        override.setOverrideNotes("Moved note");
        override.setOverrideStart(start.plusHours(2));
        override.setOverrideEnd(start.plusHours(3));
        override.setOverrideRoom("C-202");
        override.setOverrideTeacher("Mr. Minh");
        override.setOverrideColor("#ABCDEF");
        context.getScheduleService().setOccurrenceOverride(schedule.getId(), start, override);

        ScheduleOccurrence edited = null;
        for (ScheduleOccurrence occurrence : context.getScheduleService().occurrencesBetween(
                start.minusDays(1), start.plusDays(1))) {
            if (occurrence.getId() == schedule.getId() && occurrence.getOriginalStart().equals(start)) {
                edited = occurrence;
            }
        }
        assertNotNull(edited);

        Schedule copy = context.getScheduleService().duplicateOccurrenceToNextDay(
                schedule.getId(), edited.getOriginalStart());

        assertTrue(copy.getId() != schedule.getId());
        assertEquals("Moved lab " + suffix, copy.getTitle());
        assertEquals("Moved description", copy.getDescription());
        assertEquals("Moved note", copy.getNotes());
        assertEquals(edited.getStart().plusDays(1), copy.getStart());
        assertEquals(edited.getEnd().plusDays(1), copy.getEnd());
        assertEquals("C-202", copy.getRoom());
        assertEquals("Mr. Minh", copy.getTeacher());
        assertEquals("#ABCDEF", copy.getColor());
        assertEquals(Priority.HIGH, copy.getPriority());
        assertEquals(ScheduleStatus.UPCOMING, copy.getStatus());
        assertEquals(RecurrenceType.NONE, copy.getRecurrence());
        assertNull(copy.getRecurrenceEnd());

        Schedule source = context.getScheduleService().findById(schedule.getId());
        assertEquals("Lab " + suffix, source.getTitle());
        assertEquals(start, source.getStart());
        assertEquals(RecurrenceType.WEEKLY, source.getRecurrence());
    }

    @Test
    void pinLockUsesHashedStorageAndVerifiesPin() {
        SecurityService security = context.getSecurityService();
        assertFalse(security.isEnabled());
        security.enable("1234");

        assertTrue(security.isEnabled());
        assertTrue(security.verify("1234"));
        assertFalse(security.verify("4321"));
        String stored = context.getSettingsService().get("security.pin.hash", "");
        assertFalse(stored.isEmpty());
        assertFalse(stored.contains("1234"));

        byte[] salt = SecurityService.newSalt();
        String first = SecurityService.hashPin("1234", salt, 20000);
        assertEquals(first, SecurityService.hashPin("1234", salt, 20000));
        assertFalse(first.equals(SecurityService.hashPin("1234", SecurityService.newSalt(), 20000)));

        security.disable("1234");
        assertFalse(security.isEnabled());
    }

    @Test
    void mergingSubjectsRepointsEveryLinkedTable() throws Exception {
        String stamp = String.valueOf(System.nanoTime());
        Subject source = new Subject();
        source.setName("Merge source " + stamp);
        Subject target = new Subject();
        target.setName("Merge target " + stamp);
        context.getSubjectService().save(source);
        context.getSubjectService().save(target);

        String now = LocalDateTime.now().toString();
        try (Connection connection = DatabaseManager.get().newConnection()) {
            insertRow(connection, "INSERT INTO tasks(title, subject_id, created_at, updated_at) VALUES (?, ?, ?, ?)",
                    "Merge task " + stamp, source.getId(), now, now);
            insertRow(connection,
                    "INSERT INTO schedules(title, subject_id, start_ts, end_ts, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                    "Merge schedule " + stamp, source.getId(), now, now, now, now);
            insertRow(connection,
                    "INSERT INTO goals(name, subject_id, created_at, updated_at) VALUES (?, ?, ?, ?)",
                    "Merge goal " + stamp, source.getId(), now, now);
            insertRow(connection,
                    "INSERT INTO documents(name, file_path, subject_id, added_at, updated_at) VALUES (?, ?, ?, ?, ?)",
                    "Merge document " + stamp, "merge-" + stamp + ".txt", source.getId(), now, now);
            insertRow(connection,
                    "INSERT INTO study_sessions(subject_id, start_ts, end_ts, created_at) VALUES (?, ?, ?, ?)",
                    source.getId(), now, now, now);
            insertRow(connection,
                    "INSERT INTO pomodoro_sessions(subject_id, start_ts, end_ts, created_at) VALUES (?, ?, ?, ?)",
                    source.getId(), now, now, now);
            assertEquals(1, countForSubject(connection, "tasks", source.getId()));
        }

        context.getSubjectService().merge(source.getId(), target.getId());

        String[] tables = { "tasks", "schedules", "goals", "documents", "study_sessions", "pomodoro_sessions" };
        try (Connection connection = DatabaseManager.get().newConnection()) {
            for (String table : tables) {
                assertEquals(0, countForSubject(connection, table, source.getId()), table);
                assertEquals(1, countForSubject(connection, table, target.getId()), table);
            }
        }
        assertFalse(context.getSubjectService().findAll().stream().anyMatch(s -> s.getId() == source.getId()));
    }

    @Test
    void mergingSubjectIntoItselfIsRejected() {
        Subject subject = new Subject();
        subject.setName("Self merge " + System.nanoTime());
        context.getSubjectService().save(subject);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> context.getSubjectService().merge(subject.getId(), subject.getId()));
        assertEquals("Source and target subjects must be different.", exception.getMessage());
    }

    @Test
    void verifyingBackupDoesNotModifyTheBackupFile() throws Exception {
        Path backup = context.getSettingsService().backup();
        byte[] before = Files.readAllBytes(backup);

        String result = context.getSettingsService().verifyBackup(backup);

        assertTrue(result.startsWith("Backup verified:"));
        assertTrue(Arrays.equals(before, Files.readAllBytes(backup)));
        assertFalse(Files.exists(backup.resolveSibling(backup.getFileName() + "-journal")));
        assertFalse(Files.exists(backup.resolveSibling(backup.getFileName() + "-wal")));
    }

    @Test
    void verifyingNonDatabaseFileIsRejected() throws Exception {
        Path invalid = tempDir.resolve("invalid-" + System.nanoTime() + ".db");
        Files.write(invalid, "not a database".getBytes("UTF-8"));

        ValidationException exception = assertThrows(ValidationException.class,
                () -> context.getSettingsService().verifyBackup(invalid));
        assertEquals("Selected file is not a valid SQLite database.", exception.getMessage());
    }

    @Test
    void scheduleSeriesStatusAppliesToExpandedOccurrences() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withMinute(0).withSecond(0).withNano(0);
        Schedule schedule = new Schedule();
        schedule.setTitle("Series status " + System.nanoTime());
        schedule.setStart(start);
        schedule.setEnd(start.plusMinutes(45));
        schedule.setStatus(ScheduleStatus.CANCELLED);
        context.getScheduleService().save(schedule);

        ScheduleOccurrence occurrence = context.getScheduleService().occurrencesBetween(
                start.minusDays(1), start.plusDays(1)).get(0);
        assertEquals(ScheduleStatus.CANCELLED, occurrence.getStatus());
    }

    @Test
    void dashboardIncludesWeeklyStudyMinutes() {
        LocalDateTime start = LocalDateTime.now().minusDays(1).withSecond(0).withNano(0);
        context.getPomodoroService().complete(start, start.plusMinutes(45), null, null,
                PomodoroMode.FOCUS, "Weekly goal test");
        DashboardStats stats = context.getStatisticsService().dashboard();
        assertTrue(stats.getStudyMinutesWeek() >= 45);
        assertTrue(stats.getStudyMinutesMonth() >= 45);
        assertEquals(7, stats.getWeeklyStudy().size());
        assertTrue(stats.getConsistencyPercent() >= 0 && stats.getConsistencyPercent() <= 100);
        assertTrue(stats.getProductivityScore() >= 0 && stats.getProductivityScore() <= 100);
        assertEquals(context.getGoalService().findAll().size(), stats.getGoals().size());
    }

    @Test
    void linkedGoalProgressSyncsFromTasks() {
        Task first = new Task();
        first.setTitle("Sync task A");
        Task savedFirst = context.getTaskService().save(first);
        Task second = new Task();
        second.setTitle("Sync task B");
        Task savedSecond = context.getTaskService().save(second);

        Goal goal = new Goal();
        goal.setName("Sync goal");
        goal.getTaskIds().add(Integer.valueOf(savedFirst.getId()));
        goal.getTaskIds().add(Integer.valueOf(savedSecond.getId()));
        context.getGoalService().save(goal);

        context.getTaskService().setStatus(savedFirst.getId(), TaskStatus.COMPLETED);
        assertTrue(context.getGoalService().syncLinkedProgress() >= 1);
        Goal halfDone = context.getGoalService().findAll().stream()
                .filter(item -> "Sync goal".equals(item.getName()))
                .findFirst().orElseThrow(() -> new IllegalStateException("Sync goal missing"));
        assertEquals(50, halfDone.getProgress());
        assertEquals(GoalStatus.ACTIVE, halfDone.getStatus());

        context.getTaskService().setStatus(savedSecond.getId(), TaskStatus.COMPLETED);
        context.getGoalService().syncLinkedProgress();
        Goal done = context.getGoalService().findAll().stream()
                .filter(item -> "Sync goal".equals(item.getName()))
                .findFirst().orElseThrow(() -> new IllegalStateException("Sync goal missing"));
        assertEquals(100, done.getProgress());
        assertEquals(GoalStatus.COMPLETED, done.getStatus());
    }

    @Test
    void exportsWorkspaceJsonSnapshot() throws Exception {
        Task task = new Task();
        task.setTitle("JSON export marker");
        context.getTaskService().save(task);

        Path path = context.getExportService().exportWorkspaceJson();
        assertTrue(Files.exists(path));
        String json = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"version\": \"" + VersionInfo.version() + "\""));
        assertTrue(json.contains("JSON export marker"));
        assertFalse(json.contains(",\n}"));
    }

    @Test
    void musicServiceScansLibraryAndPersistsControls() throws Exception {
        Path musicDir = tempDir.resolve("v4-music");
        Files.createDirectories(musicDir);
        Files.write(musicDir.resolve("lesson.wav"), new byte[] { 1, 2, 3, 4 });
        Files.write(musicDir.resolve("focus.mp3"), new byte[] { 1, 2, 3 });

        List<MusicService.Track> tracks = context.getMusicService().scan(musicDir, true);
        assertTrue(tracks.stream().anyMatch(track -> "lesson.wav".equals(track.name()) && track.nativePlayable()));
        assertTrue(tracks.stream().anyMatch(track -> "focus.mp3".equals(track.name()) && !track.nativePlayable()));

        context.getMusicService().setVolume(42);
        context.getMusicService().setRepeat(MusicService.Repeat.ALL);
        context.getMusicService().setShuffle(true);
        assertEquals("42", context.getSettingsService().get("music.volume", null));
        assertEquals("ALL", context.getSettingsService().get("music.repeat", null));
        assertEquals("true", context.getSettingsService().get("music.shuffle", null));
        assertEquals(42, context.getMusicService().volume());
        assertEquals(MusicService.Repeat.ALL, context.getMusicService().repeat());
        assertTrue(context.getMusicService().shuffle());
    }

    @Test
    void languagePackTranslatesAndReversesUiText() {
        String original = AppConfig.getLanguage();
        try {
            AppConfig.set("general.language", "Vietnamese");
            assertEquals("Thêm công việc", Messages.tr("Add task"));
            assertEquals("Trang chủ", Messages.tr("Home"));
            assertEquals("Tìm trên YouTube", Messages.tr("Search YouTube"));
            assertEquals("Kết quả YouTube:", Messages.tr("YouTube results:"));
            assertEquals("Phát trong ứng dụng", Messages.tr("Play in app"));
            AppConfig.set("general.language", "English");
            assertEquals("Add task", Messages.tr("Thêm công việc"));
            assertEquals("Search YouTube", Messages.tr("Tìm trên YouTube"));
        } finally {
            AppConfig.set("general.language", original);
        }
    }

    @Test
    void missingIconUsesFallbackInsteadOfErrorIcon() {
        Icon icon = Icons.get("definitely-missing-icon", 16);
        assertTrue(icon != null);
        assertEquals(16, icon.getIconWidth());
        assertEquals(16, icon.getIconHeight());
    }

    @Test
    void formDialogBuildsContentAfterSubclassInitialization() {
        final String[] seen = new String[1];
        FormDialog probe = new FormDialog(null, "Probe", 320, 200) {
            private final String value = "ready";

            @Override protected JComponent buildContent() {
                seen[0] = value;
                return new JPanel();
            }

            @Override protected boolean save() {
                return true;
            }
        };
        probe.initialize();
        assertEquals("ready", seen[0]);
        probe.dispose();
    }

    @Test
    void youtubeSearchParserExtractsVideos() {
        String html = "ytInitialData={\"videoRenderer\":{\"videoId\":\"dQw4w9WgXcQ\","
                + "\"title\":{\"runs\":[{\"text\":\"Study Music \\u0026 Focus\"}]},"
                + "\"longBylineText\":{\"runs\":[{\"text\":\"Chill Beats\"}]},"
                + "\"lengthText\":{\"simpleText\":\"3:45\"}},"
                + "{\"videoRenderer\":{\"videoId\":\"aaaaaaaaaaa\","
                + "\"title\":{\"simpleText\":\"Lo-fi Rain\"},"
                + "\"ownerText\":{\"runs\":[{\"text\":\"Study Channel\"}]}}}";

        List<Video> videos = YouTubeSearchService.parse(html, 10);

        assertEquals(2, videos.size());
        assertEquals("dQw4w9WgXcQ", videos.get(0).id());
        assertEquals("Study Music & Focus", videos.get(0).title());
        assertEquals("Chill Beats", videos.get(0).channel());
        assertEquals("3:45", videos.get(0).duration());
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", videos.get(0).url());
        assertEquals("Lo-fi Rain", videos.get(1).title());
        assertEquals("Study Channel", videos.get(1).channel());
    }

    @Test
    void youtubeSearchUrlsAreEncodedAndStable() {
        String search = YouTubeSearchService.searchUrl(" study & focus ");
        assertTrue(search.startsWith("https://www.youtube.com/results?search_query="));
        assertTrue(search.endsWith("study+%26+focus"));
        assertEquals("https://www.youtube.com/watch?v=abc12345678",
                YouTubeSearchService.watchUrl("abc12345678"));
        assertTrue(YouTubeSearchService.parse(null, 5).isEmpty());
    }

    @Test
    void youtubeAudioPlayerStartsIdle() {
        assertFalse(YouTubeAudioPlayer.isPlaying());
        assertEquals("", YouTubeAudioPlayer.lastError());
    }

    @Test
    void timetableServiceActivatesPeriodsAndKeepsLinkedSchedules() {
        String suffix = String.valueOf(System.nanoTime());
        Timetable first = new Timetable();
        first.setName("Term A " + suffix);
        first.setStartDate(LocalDate.now());
        first.setEndDate(LocalDate.now().plusMonths(4));
        first.setActive(true);
        context.getTimetableService().save(first);

        Timetable second = new Timetable();
        second.setName("Term B " + suffix);
        second.setStartDate(LocalDate.now().plusMonths(4));
        second.setEndDate(LocalDate.now().plusMonths(8));
        second.setActive(true);
        context.getTimetableService().save(second);

        assertFalse(context.getTimetableService().findById(first.getId()).isActive());
        assertTrue(context.getTimetableService().findById(second.getId()).isActive());

        TimetablePeriod period = new TimetablePeriod();
        period.setTimetableId(first.getId());
        period.setPosition(1);
        period.setLabel("Period 1");
        period.setStartTime(LocalTime.of(8, 0));
        period.setEndTime(LocalTime.of(8, 45));
        context.getTimetableService().savePeriod(period);
        assertEquals(1, context.getTimetableService().periods(first.getId()).size());
        assertEquals(LocalTime.of(8, 45), context.getTimetableService().periods(first.getId()).get(0).getEndTime());

        Schedule schedule = new Schedule();
        schedule.setTitle("Linked " + suffix);
        LocalDateTime start = LocalDateTime.now().minusDays(20).withHour(8).withMinute(0).withSecond(0).withNano(0);
        schedule.setStart(start);
        schedule.setEnd(start.plusMinutes(45));
        schedule.setTimetableId(first.getId());
        context.getScheduleService().save(schedule);

        context.getTimetableService().delete(first.getId());
        assertNull(context.getScheduleService().findById(schedule.getId()).getTimetableId());
    }

    @Test
    void timetableClassesExposeRoomTeacherPeriodAndRecurrenceOverrides() {
        String suffix = String.valueOf(System.nanoTime());
        Timetable timetable = new Timetable();
        timetable.setName("Class timetable " + suffix);
        timetable.setStartDate(LocalDate.now().minusMonths(1));
        timetable.setEndDate(LocalDate.now().plusMonths(2));
        timetable.setActive(true);
        context.getTimetableService().save(timetable);

        TimetablePeriod period = new TimetablePeriod();
        period.setTimetableId(timetable.getId());
        period.setPosition(2);
        period.setLabel("Period 2");
        period.setStartTime(LocalTime.of(9, 0));
        period.setEndTime(LocalTime.of(9, 45));
        context.getTimetableService().savePeriod(period);

        Subject subject = new Subject();
        subject.setName("Timetable subject " + suffix);
        context.getSubjectService().save(subject);

        LocalDateTime start = LocalDate.now().plusDays(35).atTime(9, 0);
        Schedule schedule = new Schedule();
        schedule.setTitle("Timetable class " + suffix);
        schedule.setSubjectId(subject.getId());
        schedule.setRoom("A-201");
        schedule.setTeacher("Dr. An");
        schedule.setTimetableId(timetable.getId());
        schedule.setPeriodStart(Integer.valueOf(2));
        schedule.setPeriodEnd(Integer.valueOf(2));
        schedule.setStart(start);
        schedule.setEnd(start.plusMinutes(45));
        schedule.setRecurrence(RecurrenceType.DAILY);
        schedule.setInterval(1);
        schedule.setRecurrenceEnd(start.toLocalDate().plusDays(4));
        context.getScheduleService().save(schedule);

        Schedule loaded = context.getScheduleService().findById(schedule.getId());
        assertEquals("A-201", loaded.getRoom());
        assertEquals("Dr. An", loaded.getTeacher());
        assertEquals(timetable.getId(), loaded.getTimetableId());
        assertEquals(Integer.valueOf(2), loaded.getPeriodStart());
        assertEquals(Integer.valueOf(2), loaded.getPeriodEnd());

        List<ScheduleOccurrence> occurrences = context.getScheduleService().occurrencesBetween(
                start.toLocalDate().atStartOfDay(), start.toLocalDate().plusDays(4).atTime(23, 59));
        List<ScheduleOccurrence> ours = new java.util.ArrayList<ScheduleOccurrence>();
        for (ScheduleOccurrence occurrence : occurrences) {
            if (occurrence.getId() == schedule.getId()) {
                ours.add(occurrence);
            }
        }
        assertEquals(5, ours.size());
        assertEquals("A-201", ours.get(0).getRoom());
        assertEquals("Dr. An", ours.get(0).getTeacher());
        assertEquals(subject.getName(), ours.get(0).getSubjectName());
        assertEquals(timetable.getId(), ours.get(0).getSchedule().getTimetableId());

        context.getScheduleService().setOccurrenceStatus(schedule.getId(), start, ScheduleStatus.CANCELLED);
        context.getScheduleService().deleteOccurrence(schedule.getId(), start.plusDays(1));

        List<ScheduleOccurrence> after = context.getScheduleService().occurrencesBetween(
                start.toLocalDate().atStartOfDay(), start.toLocalDate().plusDays(4).atTime(23, 59));
        int remaining = 0;
        boolean deletedRemoved = true;
        for (ScheduleOccurrence occurrence : after) {
            if (occurrence.getId() != schedule.getId()) {
                continue;
            }
            remaining++;
            if (occurrence.getStart().toLocalDate().equals(start.toLocalDate().plusDays(1))) {
                deletedRemoved = false;
            }
        }
        assertEquals(4, remaining);
        assertTrue(deletedRemoved);
    }

    @Test
    void dashboardReportsNextUpcomingClass() {
        LocalDateTime start = LocalDateTime.now().plusMinutes(2).withSecond(0).withNano(0);
        Schedule schedule = new Schedule();
        schedule.setTitle("Next class " + System.nanoTime());
        schedule.setStart(start);
        schedule.setEnd(start.plusMinutes(45));
        context.getScheduleService().save(schedule);

        DashboardStats stats = context.getStatisticsService().dashboard();
        assertNotNull(stats.getNextSchedule());
        assertEquals(schedule.getId(), stats.getNextSchedule().getId());
        assertFalse(stats.getNextSchedule().getEnd().isBefore(LocalDateTime.now()));
    }

    @Test
    void dailyPlanSeparatesPlannedDueOverdueAndLegacyTasks() {
        LocalDate day = LocalDate.now().plusDays(5);
        String suffix = String.valueOf(System.nanoTime());

        Task planned = new Task();
        planned.setTitle("Planned " + suffix);
        planned.setDueAt(day.atTime(17, 0));
        planned.setPlanDate(day);
        planned.setStartAt(day.atTime(9, 0));
        planned.setReminderLeadMinutes(Integer.valueOf(15));
        planned.setReminderReference(ReminderReference.START);
        context.getTaskService().save(planned);

        Task dueOnly = new Task();
        dueOnly.setTitle("Due only " + suffix);
        dueOnly.setDueAt(day.atTime(18, 0));
        context.getTaskService().save(dueOnly);

        Task legacy = new Task();
        legacy.setTitle("Legacy " + suffix);
        context.getTaskService().save(legacy);

        DailyPlan plan = context.getDailyPlanService().plan(day);
        assertTrue(plan.getPlannedTasks().stream().anyMatch(task -> task.getId() == planned.getId()));
        assertTrue(plan.getDueTasks().stream().anyMatch(task -> task.getId() == dueOnly.getId()));
        assertTrue(plan.getUnscheduledTasks().stream().anyMatch(task -> task.getId() == legacy.getId()));

        LocalDate movedTo = day.plusDays(1);
        context.getDailyPlanService().moveTaskToDate(planned.getId(), movedTo);
        Task moved = context.getTaskService().findById(planned.getId());
        assertEquals(movedTo, moved.getPlanDate());
        assertEquals(day.atTime(17, 0), moved.getDueAt());
        assertEquals(movedTo.atTime(9, 0), moved.getStartAt());
        assertFalse(context.getDailyPlanService().plan(day).getPlannedTasks().stream()
                .anyMatch(task -> task.getId() == planned.getId()));
        assertTrue(context.getDailyPlanService().plan(movedTo).getPlannedTasks().stream()
                .anyMatch(task -> task.getId() == planned.getId()));
    }

    @Test
    void taskTemporalFieldsUpdateIndependentlyAndValidatePlanStartMatch() {
        LocalDate day = LocalDate.now().plusDays(9);
        String suffix = String.valueOf(System.nanoTime());

        Task task = new Task();
        task.setTitle("Temporal " + suffix);
        task.setDueAt(day.atTime(17, 0));
        context.getTaskService().save(task);

        Task loaded = context.getTaskService().findById(task.getId());
        assertNull(loaded.getPlanDate());
        assertNull(loaded.getStartAt());

        LocalDateTime newDue = day.atTime(19, 30);
        context.getTaskService().updateDue(task.getId(), newDue);
        loaded = context.getTaskService().findById(task.getId());
        assertEquals(newDue, loaded.getDueAt());
        assertNull(loaded.getPlanDate());
        assertNull(loaded.getStartAt());

        LocalDateTime start = day.atTime(9, 15);
        context.getTaskService().updateStart(task.getId(), start);
        loaded = context.getTaskService().findById(task.getId());
        assertEquals(day, loaded.getPlanDate());
        assertEquals(start, loaded.getStartAt());
        assertEquals(newDue, loaded.getDueAt());

        Task mismatched = new Task();
        mismatched.setTitle("Mismatched " + suffix);
        mismatched.setPlanDate(day);
        mismatched.setStartAt(day.plusDays(1).atTime(9, 0));
        assertThrows(ValidationException.class, () -> context.getTaskService().save(mismatched));

        LocalDate moved = day.plusDays(2);
        context.getTaskService().moveToDate(task.getId(), moved);
        loaded = context.getTaskService().findById(task.getId());
        assertEquals(moved, loaded.getPlanDate());
        assertEquals(moved.atTime(9, 15), loaded.getStartAt());
        assertEquals(newDue, loaded.getDueAt());
        assertEquals(task.getId(), loaded.getId());

        LocalDateTime laterDue = newDue.plusDays(1);
        context.getTaskService().updateDue(task.getId(), laterDue);
        loaded = context.getTaskService().findById(task.getId());
        assertEquals(moved, loaded.getPlanDate());
        assertEquals(moved.atTime(9, 15), loaded.getStartAt());
        assertEquals(laterDue, loaded.getDueAt());

        context.getTaskService().clearPlan(task.getId());
        loaded = context.getTaskService().findById(task.getId());
        assertNull(loaded.getPlanDate());
        assertNull(loaded.getStartAt());
        assertEquals(laterDue, loaded.getDueAt());
    }

    @Test
    void taskRemindersFollowStartAndDeadlineSources() {
        String suffix = String.valueOf(System.nanoTime());
        LocalDate day = LocalDate.now().plusDays(3);

        Task missingStart = new Task();
        missingStart.setTitle("Missing start " + suffix);
        missingStart.setReminderLeadMinutes(Integer.valueOf(10));
        missingStart.setReminderReference(ReminderReference.START);
        context.getTaskService().save(missingStart);
        assertTrue(taskJobs(missingStart.getId()).isEmpty());

        Task missingDue = new Task();
        missingDue.setTitle("Missing due " + suffix);
        missingDue.setReminderLeadMinutes(Integer.valueOf(10));
        missingDue.setReminderReference(ReminderReference.DEADLINE);
        context.getTaskService().save(missingDue);
        assertTrue(taskJobs(missingDue.getId()).isEmpty());

        Task startTask = new Task();
        startTask.setTitle("Start reminder " + suffix);
        startTask.setPlanDate(day);
        startTask.setStartAt(day.atTime(9, 0));
        startTask.setReminderLeadMinutes(Integer.valueOf(15));
        startTask.setReminderReference(ReminderReference.START);
        context.getTaskService().save(startTask);
        List<NotificationJob> startJobs = taskJobs(startTask.getId());
        assertEquals(1, startJobs.size());
        assertEquals(NotificationKind.TASK_START, startJobs.get(0).getKind());
        assertEquals(day.atTime(8, 45), startJobs.get(0).getFireAt());
        int startJobId = startJobs.get(0).getId();

        context.getTaskService().updateStart(startTask.getId(), day.atTime(10, 0));
        List<NotificationJob> rescheduled = taskJobs(startTask.getId());
        assertEquals(1, rescheduled.size());
        assertEquals(startJobId, rescheduled.get(0).getId());
        assertEquals(day.atTime(9, 45), rescheduled.get(0).getFireAt());

        context.getTaskService().setStatus(startTask.getId(), TaskStatus.COMPLETED);
        assertTrue(taskJobs(startTask.getId()).stream()
                .noneMatch(job -> job.getStatus() == NotificationStatus.PENDING
                        || job.getStatus() == NotificationStatus.SNOOZED));

        Task dueTask = new Task();
        dueTask.setTitle("Due reminder " + suffix);
        dueTask.setDueAt(day.atTime(17, 0));
        dueTask.setReminderLeadMinutes(Integer.valueOf(30));
        dueTask.setReminderReference(ReminderReference.DEADLINE);
        context.getTaskService().save(dueTask);
        List<NotificationJob> dueJobs = taskJobs(dueTask.getId());
        assertEquals(1, dueJobs.size());
        assertEquals(NotificationKind.TASK_DEADLINE, dueJobs.get(0).getKind());
        assertEquals(day.atTime(16, 30), dueJobs.get(0).getFireAt());
    }

    @Test
    void movingTaskToTodayKeepsIdentityAndLogsPlanChange() {
        String suffix = String.valueOf(System.nanoTime());
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        Task task = new Task();
        task.setTitle("Move " + suffix);
        task.setPlanDate(tomorrow);
        task.setStartAt(tomorrow.atTime(8, 0));
        task.setDueAt(tomorrow.atTime(17, 0));
        context.getTaskService().save(task);
        int before = context.getTaskService().findAll().size();

        context.getDailyPlanService().moveTaskToToday(task.getId());

        assertEquals(before, context.getTaskService().findAll().size());
        Task moved = context.getTaskService().findById(task.getId());
        assertEquals(task.getId(), moved.getId());
        assertEquals(LocalDate.now(), moved.getPlanDate());
        assertEquals(LocalDate.now().atTime(8, 0), moved.getStartAt());
        assertEquals(tomorrow.atTime(17, 0), moved.getDueAt());

        assertTrue(context.getStatisticsService().dashboard().getRecentUpdates().stream()
                .anyMatch(log -> log.getEntityType().equals("task") && log.getEntityId() == task.getId()
                        && log.getAction().equals("planned")));
    }

    private List<NotificationJob> taskJobs(int taskId) {
        List<NotificationJob> jobs = new java.util.ArrayList<NotificationJob>();
        for (NotificationJob job : context.getNotificationService().all(2000)) {
            if (job.getEntityType() == NotificationEntityType.TASK && job.getEntityId() == taskId) {
                jobs.add(job);
            }
        }
        return jobs;
    }

    @Test
    void notificationServiceDedupesDeliversCancelsAndSkipsStaleEntities() {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        String suffix = String.valueOf(System.nanoTime());

        Task task = new Task();
        task.setTitle("Notify " + suffix);
        task.setDueAt(now.plusMinutes(2));
        task.setReminderLeadMinutes(Integer.valueOf(0));
        task.setReminderReference(ReminderReference.DEADLINE);
        context.getTaskService().save(task);

        NotificationJobRepository repository = new NotificationJobRepository();
        List<NotificationJob> jobs = context.getNotificationService().all(1000);
        List<NotificationJob> taskJobs = new java.util.ArrayList<NotificationJob>();
        for (NotificationJob job : jobs) {
            if (job.getEntityType() == NotificationEntityType.TASK && job.getEntityId() == task.getId()) {
                taskJobs.add(job);
            }
        }
        assertEquals(1, taskJobs.size());
        context.getNotificationService().syncTask(task);
        long stillOne = context.getNotificationService().all(1000).stream()
                .filter(job -> job.getEntityType() == NotificationEntityType.TASK && job.getEntityId() == task.getId())
                .count();
        assertEquals(1L, stillOne);

        List<NotificationJob> delivered = context.getNotificationScheduler().tick(now.plusMinutes(3));
        assertTrue(delivered.stream().anyMatch(job -> job.getId() == taskJobs.get(0).getId()));
        assertEquals(NotificationStatus.SENT,
                repository.findById(taskJobs.get(0).getId()).get().getStatus());

        Task cancelled = new Task();
        cancelled.setTitle("Cancel notify " + suffix);
        cancelled.setDueAt(now.plusMinutes(20));
        cancelled.setReminderLeadMinutes(Integer.valueOf(0));
        context.getTaskService().save(cancelled);
        context.getTaskService().setStatus(cancelled.getId(), TaskStatus.COMPLETED);
        assertTrue(context.getNotificationService().all(1000).stream()
                .filter(job -> job.getEntityType() == NotificationEntityType.TASK
                        && job.getEntityId() == cancelled.getId())
                .noneMatch(job -> job.getStatus() == NotificationStatus.PENDING
                        || job.getStatus() == NotificationStatus.SNOOZED));

        NotificationJob ghost = new NotificationJob();
        ghost.setKind(NotificationKind.TASK_DEADLINE);
        ghost.setEntityType(NotificationEntityType.TASK);
        ghost.setEntityId(Integer.MAX_VALUE - 1);
        ghost.setFireAt(now.minusMinutes(1));
        ghost.setTitle("Ghost");
        ghost.setDedupeKey("ghost:" + suffix);
        int ghostId = repository.insert(ghost);
        assertFalse(context.getNotificationService().deliverDue(now.plusMinutes(1)).stream()
                .anyMatch(job -> job.getId() == ghostId));
        assertEquals(NotificationStatus.SKIPPED, repository.findById(ghostId).get().getStatus());
    }

    @Test
    void scheduleOverridesAndSplitPreserveOccurrenceIdentity() {
        String suffix = String.valueOf(System.nanoTime());
        String baseName = "Algorithm " + suffix;
        LocalDateTime start = LocalDateTime.now().plusDays(60).withHour(8).withMinute(0).withSecond(0).withNano(0);
        Schedule schedule = new Schedule();
        schedule.setTitle(baseName);
        schedule.setStart(start);
        schedule.setEnd(start.plusMinutes(90));
        schedule.setRecurrence(RecurrenceType.WEEKLY);
        context.getScheduleService().save(schedule);

        List<ScheduleOccurrence> occurrences = context.getScheduleService().occurrencesBetween(
                start.minusDays(1), start.plusDays(28));
        List<ScheduleOccurrence> own = new java.util.ArrayList<ScheduleOccurrence>();
        for (ScheduleOccurrence occurrence : occurrences) {
            if (occurrence.getId() == schedule.getId()) {
                own.add(occurrence);
            }
        }
        assertTrue(own.size() >= 3);
        ScheduleOccurrence first = own.get(0);
        ScheduleOccurrence second = own.get(1);

        ScheduleException override = new ScheduleException();
        override.setStatus(ScheduleStatus.IN_PROGRESS);
        override.setNotes("Occurrence note");
        override.setOverrideTitle("Moved " + baseName);
        override.setOverrideNotes("Moved note");
        override.setOverrideStart(first.getStart().plusHours(2));
        override.setOverrideEnd(first.getEnd().plusHours(2));
        context.getScheduleService().setOccurrenceOverride(schedule.getId(), first.getOriginalStart(), override);

        ScheduleOccurrence edited = null;
        for (ScheduleOccurrence occurrence : context.getScheduleService().occurrencesBetween(
                first.getStart().minusDays(1), first.getStart().plusDays(1))) {
            if (occurrence.getId() == schedule.getId() && occurrence.getOriginalStart().equals(first.getOriginalStart())) {
                edited = occurrence;
            }
        }
        assertNotNull(edited);
        assertEquals(first.getOriginalStart(), edited.getOriginalStart());
        assertEquals(first.getStart().plusHours(2), edited.getStart());
        assertEquals("Moved " + baseName, edited.getTitle());
        assertEquals("Moved note", edited.getNotes());
        assertEquals(ScheduleStatus.IN_PROGRESS, edited.getStatus());

        Schedule updated = new Schedule();
        updated.setTitle("Split " + baseName);
        updated.setStart(second.getOriginalStart());
        updated.setEnd(second.getOriginalStart().plusMinutes(60));
        updated.setRecurrence(RecurrenceType.WEEKLY);
        updated.setNotes("Future series");
        Schedule split = context.getScheduleService().editSeries(updated, schedule.getId(),
                second.getOriginalStart(), SeriesEditMode.THIS_AND_FUTURE, false);

        Schedule old = context.getScheduleService().findById(schedule.getId());
        assertEquals(second.getOriginalStart().toLocalDate().minusDays(1), old.getRecurrenceEnd());
        assertEquals("Split " + baseName, split.getTitle());

        List<ScheduleOccurrence> future = context.getScheduleService().occurrencesBetween(
                second.getOriginalStart().minusDays(1), second.getOriginalStart().plusDays(28));
        boolean foundSplit = false;
        for (ScheduleOccurrence occurrence : future) {
            if (occurrence.getId() == split.getId()) {
                foundSplit = true;
                assertEquals("Split " + baseName, occurrence.getTitle());
            }
        }
        assertTrue(foundSplit);
    }

    @Test
    void organizesSubtasksDependenciesAndBlocksCompletion() {
        Task parent = new Task();
        parent.setTitle("Parent " + System.nanoTime());
        parent.setEstimatedMinutes(120);
        parent.setSortOrder(4);
        context.getTaskService().save(parent);

        Task child = new Task();
        child.setTitle("Child " + System.nanoTime());
        child.setParentTaskId(parent.getId());
        child.setEstimatedMinutes(30);
        child.setActualMinutes(15);
        context.getTaskService().save(child);

        Task prerequisite = new Task();
        prerequisite.setTitle("Prerequisite " + System.nanoTime());
        context.getTaskService().save(prerequisite);
        context.getTaskService().setDependencies(child.getId(), Arrays.asList(prerequisite.getId()));

        Task storedParent = context.getTaskService().findById(parent.getId());
        assertEquals(Integer.valueOf(120), storedParent.getEstimatedMinutes());
        assertEquals(4, storedParent.getSortOrder());
        assertEquals(1, storedParent.getChildCount());

        Task storedChild = context.getTaskService().findById(child.getId());
        assertTrue(storedChild.isSubtask());
        assertEquals(Integer.valueOf(parent.getId()), storedChild.getParentTaskId());
        assertEquals(Integer.valueOf(15), storedChild.getActualMinutes());
        assertEquals(Arrays.asList(prerequisite.getId()), storedChild.getDependencyIds());

        assertThrows(ValidationException.class,
                () -> context.getTaskService().setStatus(child.getId(), TaskStatus.COMPLETED));
        context.getTaskService().setStatus(prerequisite.getId(), TaskStatus.COMPLETED);
        context.getTaskService().setStatus(child.getId(), TaskStatus.COMPLETED);
        assertEquals(TaskStatus.COMPLETED, context.getTaskService().findById(child.getId()).getStatus());

        assertTrue(context.getTaskService().findSubtasks(parent.getId()).stream()
                .anyMatch(task -> task.getId() == child.getId()));
        assertTrue(context.getTaskService().findTopLevel().stream()
                .anyMatch(task -> task.getId() == parent.getId()));
    }

    @Test
    void managesSubjectTopicsMetadataAndOrdering() {
        String suffix = String.valueOf(System.nanoTime());
        Subject subject = new Subject();
        subject.setName("Physics " + suffix);
        subject.setTeacher("Dr. Curie");
        subject.setIcon("atom");
        subject.setObjectives("Understand motion");
        context.getSubjectService().save(subject);

        Subject stored = context.getSubjectService().findAll().stream()
                .filter(item -> item.getId() == subject.getId()).findFirst().get();
        assertEquals("Dr. Curie", stored.getTeacher());
        assertEquals("atom", stored.getIcon());
        assertEquals("Understand motion", stored.getObjectives());

        SubjectTopic mechanics = new SubjectTopic();
        mechanics.setSubjectId(subject.getId());
        mechanics.setName("Mechanics");
        context.getSubjectService().saveTopic(mechanics);
        SubjectTopic child = new SubjectTopic();
        child.setSubjectId(subject.getId());
        child.setParentId(mechanics.getId());
        child.setName("Newton's laws");
        context.getSubjectService().saveTopic(child);
        SubjectTopic optics = new SubjectTopic();
        optics.setSubjectId(subject.getId());
        optics.setName("Optics");
        context.getSubjectService().saveTopic(optics);

        assertEquals(0, mechanics.getPosition());
        assertNotNull(child.getPosition());

        context.getSubjectService().reorderTopics(Arrays.asList(optics.getId(), mechanics.getId()));
        List<SubjectTopic> topics = context.getSubjectService().topics(subject.getId());
        SubjectTopic reloadedOptics = findTopic(topics, optics.getId());
        SubjectTopic reloadedMechanics = findTopic(topics, mechanics.getId());
        assertNotNull(reloadedOptics);
        assertNotNull(reloadedMechanics);
        assertEquals(0, reloadedOptics.getPosition());
        assertEquals(1, reloadedMechanics.getPosition());

        context.getSubjectService().deleteTopic(optics.getId());
        assertFalse(context.getSubjectService().topics(subject.getId()).stream()
                .anyMatch(topic -> topic.getId() == optics.getId()));
    }

    @Test
    void persistsAndResetsDashboardLayoutOrderAndVisibility() {
        DashboardLayoutService layouts = context.getDashboardLayoutService();
        DashboardLayout layout = layouts.layout();
        DashboardWidget tasks = layout.find(DashboardLayoutService.TASKS);
        assertNotNull(tasks);
        tasks.setVisible(false);
        layout.getWidgets().remove(tasks);
        layout.getWidgets().add(0, tasks);
        layouts.save(layout);

        DashboardLayout reloaded = layouts.layout();
        assertFalse(reloaded.find(DashboardLayoutService.TASKS).isVisible());
        assertEquals(DashboardLayoutService.TASKS, reloaded.getWidgets().get(0).getId());

        DashboardLayout focused = layouts.visibleLayout(true);
        assertEquals(3, focused.getWidgets().size());
        assertTrue(focused.find(DashboardLayoutService.TASKS).isVisible());

        layouts.reset();
        DashboardLayout reset = layouts.layout();
        List<String> ids = new ArrayList<String>();
        for (DashboardWidget widget : reset.getWidgets()) {
            ids.add(widget.getId());
            assertTrue(widget.isVisible());
        }
        assertEquals(DashboardLayoutService.defaultOrder(), ids);
    }

    private static SubjectTopic findTopic(List<SubjectTopic> topics, int id) {
        for (SubjectTopic topic : topics) {
            if (topic.getId() == id) {
                return topic;
            }
        }
        return null;
    }

    private static void insertRow(Connection connection, String sql, Object... values) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                statement.setObject(i + 1, values[i]);
            }
            statement.executeUpdate();
        }
    }

    private static int countForSubject(Connection connection, String table, int subjectId) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM " + table + " WHERE subject_id = ?")) {
            statement.setInt(1, subjectId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }
}
