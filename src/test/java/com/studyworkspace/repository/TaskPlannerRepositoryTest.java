package com.studyworkspace.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyworkspace.database.DatabaseBootstrap;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;

class TaskPlannerRepositoryTest {
    @TempDir
    Path tempDir;

    @Test
    void storesIndependentPlanStartAndDeadlineFields() throws Exception {
        Path database = tempDir.resolve("planner.db");
        DatabaseBootstrap.initialize(database, tempDir.resolve("backups"));
        try (Connection connection = open(database)) {
            connection.setAutoCommit(false);
            TaskRepository repository = new TaskRepository();
            LocalDate day = LocalDate.of(2026, 5, 12);

            Task dueOnly = task("Due only");
            dueOnly.setDueAt(day.atTime(17, 0));
            int dueId = repository.insert(connection, dueOnly);

            Task planned = task("Planned");
            planned.setPlanDate(day);
            planned.setStartAt(day.atTime(9, 30));
            int plannedId = repository.insert(connection, planned);

            Task undated = task("Undated");
            int undatedId = repository.insert(connection, undated);

            Task storedDue = repository.findById(connection, dueId).get();
            assertNull(storedDue.getPlanDate());
            assertNull(storedDue.getStartAt());
            assertEquals(day.atTime(17, 0), storedDue.getDueAt());

            Task storedPlanned = repository.findById(connection, plannedId).get();
            assertEquals(day, storedPlanned.getPlanDate());
            assertEquals(day.atTime(9, 30), storedPlanned.getStartAt());
            assertNull(storedPlanned.getDueAt());

            Task storedUndated = repository.findById(connection, undatedId).get();
            assertNull(storedUndated.getPlanDate());
            assertNull(storedUndated.getStartAt());
            assertNull(storedUndated.getDueAt());

            storedDue.setPlanDate(day.plusDays(1));
            repository.update(connection, storedDue);
            Task afterPlan = repository.findById(connection, dueId).get();
            assertEquals(day.plusDays(1), afterPlan.getPlanDate());
            assertNull(afterPlan.getStartAt());
            assertEquals(day.atTime(17, 0), afterPlan.getDueAt());

            afterPlan.setStartAt(day.plusDays(1).atTime(8, 0));
            repository.update(connection, afterPlan);
            Task afterStart = repository.findById(connection, dueId).get();
            assertEquals(day.plusDays(1), afterStart.getPlanDate());
            assertEquals(day.plusDays(1).atTime(8, 0), afterStart.getStartAt());
            assertEquals(day.atTime(17, 0), afterStart.getDueAt());

            afterStart.setDueAt(day.plusDays(1).atTime(18, 0));
            repository.update(connection, afterStart);
            Task afterDue = repository.findById(connection, dueId).get();
            assertEquals(day.plusDays(1).atTime(8, 0), afterDue.getStartAt());
            assertEquals(day.plusDays(1).atTime(18, 0), afterDue.getDueAt());

            storedPlanned.setPlanDate(null);
            storedPlanned.setStartAt(null);
            repository.update(connection, storedPlanned);
            Task cleared = repository.findById(connection, plannedId).get();
            assertNull(cleared.getPlanDate());
            assertNull(cleared.getStartAt());
            assertNull(cleared.getDueAt());

            connection.commit();
        }
    }

    @Test
    void findsPlannedUnplannedOverdueDueAndUpcomingTasks() throws Exception {
        Path database = tempDir.resolve("planner-queries.db");
        DatabaseBootstrap.initialize(database, tempDir.resolve("backups"));
        try (Connection connection = open(database)) {
            connection.setAutoCommit(false);
            TaskRepository repository = new TaskRepository();
            LocalDate today = LocalDate.of(2026, 5, 12);
            LocalDateTime now = today.atTime(12, 0);

            Task planned = task("Planned");
            planned.setPlanDate(today);
            planned.setStartAt(today.atTime(9, 0));
            planned.setDueAt(today.atTime(17, 0));
            int plannedId = repository.insert(connection, planned);

            Task second = task("Second");
            second.setPlanDate(today);
            second.setStartAt(today.atTime(8, 0));
            int secondId = repository.insert(connection, second);

            Task dueOnly = task("Due only");
            dueOnly.setDueAt(today.atTime(15, 0));
            int dueOnlyId = repository.insert(connection, dueOnly);

            Task overdue = task("Overdue");
            overdue.setDueAt(now.minusDays(1));
            int overdueId = repository.insert(connection, overdue);

            Task completedOverdue = task("Completed overdue");
            completedOverdue.setDueAt(now.minusDays(1));
            completedOverdue.setStatus(TaskStatus.COMPLETED);
            int completedOverdueId = repository.insert(connection, completedOverdue);

            Task undated = task("Undated");
            int undatedId = repository.insert(connection, undated);

            Task upcomingTask = task("Upcoming");
            upcomingTask.setPlanDate(today.plusDays(1));
            upcomingTask.setStartAt(today.plusDays(1).atTime(9, 0));
            int upcomingId = repository.insert(connection, upcomingTask);

            List<Task> plannedTasks = repository.findByPlanDate(connection, today);
            assertTrue(containsTask(plannedTasks, plannedId));
            assertTrue(containsTask(plannedTasks, secondId));
            assertEquals(secondId, plannedTasks.get(0).getId());
            assertFalse(containsTask(plannedTasks, dueOnlyId));

            List<Task> dueTasks = repository.findByDueDate(connection, today);
            assertTrue(containsTask(dueTasks, plannedId));
            assertTrue(containsTask(dueTasks, dueOnlyId));

            List<Task> unplanned = repository.findUnplanned(connection);
            assertTrue(containsTask(unplanned, dueOnlyId));
            assertTrue(containsTask(unplanned, undatedId));
            assertFalse(containsTask(unplanned, plannedId));

            List<Task> overdueTasks = repository.findOverdue(connection, now);
            assertTrue(containsTask(overdueTasks, overdueId));
            assertFalse(containsTask(overdueTasks, completedOverdueId));
            assertFalse(containsTask(overdueTasks, dueOnlyId));

            List<Task> upcoming = repository.findUpcoming(connection, today);
            assertTrue(containsTask(upcoming, upcomingId));
            assertFalse(containsTask(upcoming, plannedId));
            assertFalse(containsTask(upcoming, dueOnlyId));

            connection.commit();
        }
    }

    @Test
    void readsTaskWithoutNewPlanFields() throws Exception {
        Path database = tempDir.resolve("planner-legacy.db");
        DatabaseBootstrap.initialize(database, tempDir.resolve("backups"));
        try (Connection connection = open(database)) {
            connection.setAutoCommit(false);
            TaskRepository repository = new TaskRepository();
            LocalDateTime due = LocalDate.of(2026, 5, 12).atTime(17, 0);

            Task legacy = task("Legacy");
            legacy.setDueAt(due);
            int id = repository.insert(connection, legacy);

            Task stored = repository.findById(connection, id).get();
            assertNull(stored.getPlanDate());
            assertNull(stored.getStartAt());
            assertEquals(due, stored.getDueAt());
            assertNull(stored.getReminderLeadMinutes());

            connection.commit();
        }
    }

    private static Task task(String title) {
        Task task = new Task();
        task.setTitle(title);
        task.setCreatedAt(LocalDateTime.of(2026, 5, 1, 12, 0));
        return task;
    }

    private static boolean containsTask(List<Task> tasks, int id) {
        for (Task task : tasks) {
            if (task.getId() == id) {
                return true;
            }
        }
        return false;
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
