package com.studyworkspace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.model.PomodoroMode;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TopicKind;
import com.studyworkspace.model.TopicStudyStats;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TopicAnalyticsTest {
    @TempDir
    static Path tempDir;
    private AppContext context;

    @BeforeAll
    void setUp() throws Exception {
        System.setProperty("user.home", tempDir.toString());
        AppConfig.set("storage.dataDir", tempDir.toString());
        context = new AppContext();
    }

    @Test
    void topicStudyTimeAggregatesAndPomodoroNotDoubleCounted() {
        Subject subject = new Subject();
        subject.setName("Analytics Subject");
        context.getSubjectService().save(subject);

        SubjectTopic topic = new SubjectTopic();
        topic.setSubjectId(subject.getId());
        topic.setName("Limits");
        topic.setKind(TopicKind.TOPIC);
        context.getSubjectService().saveTopic(topic);

        Task task = new Task();
        task.setTitle("Practice limits");
        task.setSubjectId(subject.getId());
        task.setTopicId(topic.getId());
        context.getTaskService().save(task);

        LocalDate day = LocalDate.now().minusDays(1);
        // One completed focus pomodoro creates one pomodoro_session AND one linked study_session (authoritative).
        context.getPomodoroService().complete(day.atTime(9, 0), day.atTime(9, 25),
                Integer.valueOf(subject.getId()), Integer.valueOf(topic.getId()), Integer.valueOf(task.getId()),
                PomodoroMode.FOCUS, "focus");

        // A manual/non-pomodoro study session (e.g. schedule completion style) is represented only in study_sessions.
        com.studyworkspace.model.StudySession manual = new com.studyworkspace.model.StudySession();
        manual.setSubjectId(subject.getId());
        manual.setTopicId(topic.getId());
        manual.setStart(day.atTime(10, 0));
        manual.setEnd(day.atTime(10, 30));
        manual.setDurationMinutes(30);
        manual.setNotes("manual");
        new com.studyworkspace.repository.StudySessionRepository().insert(manual);

        List<TopicStudyStats> stats = context.getStudyAnalyticsService().topicStats(day.minusDays(1), day.plusDays(1), Integer.valueOf(subject.getId()));
        TopicStudyStats row = null;
        for (TopicStudyStats s : stats) { if (s.getTopicId() == topic.getId()) { row = s; break; } }
        // Expected: 25 (pomodoro focus -> study_session) + 30 (manual) = 55, NOT 80 (would mean pomodoro double-counted).
        assertTrue(row != null);
        assertEquals(55, row.getTotalMinutes());
        assertEquals(2, row.getSessionCount());
        assertEquals(27, row.getAverageMinutes()); // integer avg 55/2
        assertTrue(row.getLastStudiedAt() != null);

        // Subject total via same authoritative source includes topic minutes.
        long subjectTotal = context.getStudyAnalyticsService().totalMinutes(day.minusDays(1), day.plusDays(1), Integer.valueOf(subject.getId()), null);
        assertEquals(55, subjectTotal);
    }
}
