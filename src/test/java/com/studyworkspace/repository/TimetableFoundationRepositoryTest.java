package com.studyworkspace.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyworkspace.database.DatabaseBootstrap;
import com.studyworkspace.model.NotificationEntityType;
import com.studyworkspace.model.NotificationJob;
import com.studyworkspace.model.NotificationKind;
import com.studyworkspace.model.NotificationStatus;
import com.studyworkspace.model.ReminderReference;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.model.ScheduleException;
import com.studyworkspace.model.ScheduleOccurrence;
import com.studyworkspace.model.ScheduleStatus;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.Timetable;
import com.studyworkspace.model.TimetablePeriod;

class TimetableFoundationRepositoryTest {
    @TempDir
    Path tempDir;

    @Test
    void persistsTimetableTaskOverridesAndNotificationJobs() throws Exception {
        Path database = tempDir.resolve("foundation.db");
        DatabaseBootstrap.initialize(database, tempDir.resolve("backups"));
        try (Connection connection = open(database)) {
            connection.setAutoCommit(false);

            Subject subject = new Subject();
            subject.setName("Physics");
            int subjectId = new SubjectRepository().insert(connection, subject);

            TimetableRepository timetableRepository = new TimetableRepository();
            Timetable timetable = new Timetable();
            timetable.setName("Học kỳ 1");
            timetable.setStartDate(LocalDate.of(2026, 9, 1));
            timetable.setEndDate(LocalDate.of(2027, 1, 15));
            int timetableId = timetableRepository.insert(connection, timetable);
            timetableRepository.activate(connection, timetableId);
            assertEquals(timetableId, timetableRepository.findActive(connection).get().getId());

            TimetablePeriodRepository periodRepository = new TimetablePeriodRepository();
            TimetablePeriod period = new TimetablePeriod();
            period.setTimetableId(timetableId);
            period.setPosition(1);
            period.setLabel("Tiết 1");
            period.setStartTime(LocalTime.of(8, 0));
            period.setEndTime(LocalTime.of(8, 45));
            int periodId = periodRepository.insert(connection, period);
            TimetablePeriod storedPeriod = periodRepository.findByTimetable(connection, timetableId).get(0);
            assertEquals(periodId, storedPeriod.getId());
            assertEquals(LocalTime.of(8, 0), storedPeriod.getStartTime());
            assertEquals(LocalTime.of(8, 45), storedPeriod.getEndTime());

            ScheduleRepository scheduleRepository = new ScheduleRepository();
            Schedule schedule = new Schedule();
            schedule.setSubjectId(subjectId);
            schedule.setTitle("Dao động cơ");
            schedule.setStart(LocalDateTime.of(2026, 9, 7, 8, 0));
            schedule.setEnd(LocalDateTime.of(2026, 9, 7, 9, 30));
            schedule.setTimetableId(timetableId);
            schedule.setRoom("A101");
            schedule.setTeacher("Thầy Minh");
            schedule.setPeriodStart(1);
            schedule.setPeriodEnd(2);
            int scheduleId = scheduleRepository.insert(connection, schedule);
            Schedule storedSchedule = scheduleRepository.findById(connection, scheduleId).get();
            assertEquals(timetableId, storedSchedule.getTimetableId());
            assertEquals("A101", storedSchedule.getRoom());
            assertEquals("Thầy Minh", storedSchedule.getTeacher());
            assertEquals(Integer.valueOf(1), storedSchedule.getPeriodStart());
            assertEquals(Integer.valueOf(2), storedSchedule.getPeriodEnd());

            ScheduleException exception = new ScheduleException();
            exception.setScheduleId(scheduleId);
            exception.setOccurrenceStart(LocalDateTime.of(2026, 9, 7, 8, 0));
            exception.setStatus(ScheduleStatus.UPCOMING);
            exception.setOverrideSubjectId(subjectId);
            exception.setOverrideTitle("Dao động cơ - bù");
            exception.setOverrideDescription("Học bù");
            exception.setOverrideStart(LocalDateTime.of(2026, 9, 7, 10, 0));
            exception.setOverrideEnd(LocalDateTime.of(2026, 9, 7, 11, 30));
            exception.setOverrideRoom("B202");
            exception.setOverrideTeacher("Cô Lan");
            exception.setOverrideColor("#EF4444");
            exception.setOverrideNotes("Mang máy tính");
            scheduleRepository.saveException(connection, exception);

            ScheduleException storedException = scheduleRepository.findExceptions(connection, scheduleId).get(0);
            assertEquals("Dao động cơ - bù", storedException.getOverrideTitle());
            assertEquals("Học bù", storedException.getOverrideDescription());
            assertEquals(LocalDateTime.of(2026, 9, 7, 10, 0), storedException.getOverrideStart());
            assertEquals(LocalDateTime.of(2026, 9, 7, 11, 30), storedException.getOverrideEnd());
            assertEquals("B202", storedException.getOverrideRoom());
            assertEquals("Cô Lan", storedException.getOverrideTeacher());
            assertEquals("#EF4444", storedException.getOverrideColor());
            assertEquals("Mang máy tính", storedException.getOverrideNotes());

            ScheduleOccurrence occurrence = new ScheduleOccurrence(storedSchedule,
                    LocalDateTime.of(2026, 9, 7, 8, 0),
                    LocalDateTime.of(2026, 9, 7, 10, 0),
                    LocalDateTime.of(2026, 9, 7, 11, 30));
            assertEquals(LocalDateTime.of(2026, 9, 7, 8, 0), occurrence.getOriginalStart());
            assertEquals(LocalDateTime.of(2026, 9, 7, 10, 0), occurrence.getStart());
            assertEquals("A101", occurrence.getRoom());

            TaskRepository taskRepository = new TaskRepository();
            Task task = new Task();
            task.setSubjectId(subjectId);
            task.setTitle("Làm bài tập");
            task.setDueAt(LocalDateTime.of(2026, 9, 8, 17, 0));
            task.setPlanDate(LocalDate.of(2026, 9, 7));
            task.setStartAt(LocalDateTime.of(2026, 9, 7, 14, 0));
            task.setReminderLeadMinutes(30);
            task.setReminderReference(ReminderReference.START);
            int taskId = taskRepository.insert(connection, task);
            Task storedTask = taskRepository.findById(connection, taskId).get();
            assertEquals(LocalDate.of(2026, 9, 7), storedTask.getPlanDate());
            assertEquals(LocalDateTime.of(2026, 9, 7, 14, 0), storedTask.getStartAt());
            assertEquals(Integer.valueOf(30), storedTask.getReminderLeadMinutes());
            assertEquals(ReminderReference.START, storedTask.getReminderReference());
            assertEquals(LocalDateTime.of(2026, 9, 8, 17, 0), storedTask.getDueAt());
            assertEquals(1, taskRepository.findByPlanDate(connection, LocalDate.of(2026, 9, 7)).size());

            Task legacy = new Task();
            legacy.setTitle("Chỉ có hạn");
            legacy.setDueAt(LocalDateTime.of(2026, 9, 9, 17, 0));
            int legacyId = taskRepository.insert(connection, legacy);
            Task storedLegacy = taskRepository.findById(connection, legacyId).get();
            assertNull(storedLegacy.getPlanDate());
            assertNull(storedLegacy.getStartAt());
            assertEquals(ReminderReference.DEADLINE, storedLegacy.getReminderReference());

            NotificationJobRepository jobRepository = new NotificationJobRepository();
            NotificationJob job = new NotificationJob();
            job.setKind(NotificationKind.TASK_START);
            job.setEntityType(NotificationEntityType.TASK);
            job.setEntityId(taskId);
            job.setFireAt(LocalDateTime.now().minusMinutes(1));
            job.setTitle("Làm bài tập");
            job.setBody("Bắt đầu lúc 14:00");
            job.setDedupeKey("task:" + taskId + ":start");
            int jobId = jobRepository.insert(connection, job);
            assertTrue(jobId > 0);
            NotificationJob storedJob = jobRepository.findByDedupeKey(connection, job.getDedupeKey()).get();
            assertEquals(NotificationStatus.PENDING, storedJob.getStatus());
            assertEquals(1, jobRepository.findDue(connection,
                    LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1)).size());
            assertEquals(0, jobRepository.insertOrIgnore(connection, job));

            jobRepository.updateStatus(connection, jobId, NotificationStatus.SENT);
            NotificationJob sent = jobRepository.findByDedupeKey(connection, job.getDedupeKey()).get();
            assertEquals(NotificationStatus.SENT, sent.getStatus());
            assertNotNull(sent.getSentAt());

            LocalDateTime next = LocalDateTime.now().plusHours(2);
            jobRepository.reschedule(connection, jobId, next);
            NotificationJob rescheduled = jobRepository.findByDedupeKey(connection, job.getDedupeKey()).get();
            assertEquals(NotificationStatus.PENDING, rescheduled.getStatus());
            assertEquals(next, rescheduled.getFireAt());

            LocalDateTime snoozeUntil = LocalDateTime.now().plusMinutes(10);
            jobRepository.snooze(connection, jobId, snoozeUntil);
            NotificationJob snoozed = jobRepository.findByDedupeKey(connection, job.getDedupeKey()).get();
            assertEquals(NotificationStatus.SNOOZED, snoozed.getStatus());
            assertEquals(snoozeUntil, snoozed.getSnoozeUntil());

            Timetable second = new Timetable();
            second.setName("Học kỳ 2");
            second.setStartDate(LocalDate.of(2027, 1, 16));
            second.setEndDate(LocalDate.of(2027, 5, 30));
            int secondId = timetableRepository.insert(connection, second);
            timetableRepository.activate(connection, secondId);
            assertFalse(timetableRepository.findById(connection, timetableId).get().isActive());
            assertEquals(secondId, timetableRepository.findActive(connection).get().getId());

            Schedule linkedSchedule = new Schedule();
            linkedSchedule.setTitle("Lịch liên kết");
            linkedSchedule.setStart(LocalDateTime.of(2027, 2, 1, 8, 0));
            linkedSchedule.setEnd(LocalDateTime.of(2027, 2, 1, 9, 0));
            linkedSchedule.setTimetableId(secondId);
            int linkedScheduleId = scheduleRepository.insert(connection, linkedSchedule);
            timetableRepository.delete(connection, secondId);
            assertFalse(timetableRepository.findById(connection, secondId).isPresent());
            Schedule unlinkedSchedule = scheduleRepository.findById(connection, linkedScheduleId).get();
            assertNull(unlinkedSchedule.getTimetableId());

            connection.commit();
        }
    }

    private Connection open(Path database) throws Exception {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
        return connection;
    }
}
