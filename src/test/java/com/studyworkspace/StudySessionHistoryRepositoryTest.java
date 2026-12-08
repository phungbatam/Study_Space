package com.studyworkspace;

import static org.junit.jupiter.api.Assertions.*;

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
import com.studyworkspace.model.SessionReflection;
import com.studyworkspace.model.StudySession;
import com.studyworkspace.model.StudySessionPage;
import com.studyworkspace.model.StudySessionQuery;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.TopicKind;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.model.Schedule;
import com.studyworkspace.repository.ScheduleRepository;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StudySessionHistoryRepositoryTest {
    @TempDir
    static Path tempDir;
    private AppContext context;
    private final StudySessionRepository repo = new StudySessionRepository();

    private Subject math;
    private Subject english;
    private SubjectTopic algebra;
    private SubjectTopic reading;
    private StudySession mathPomodoro;
    private StudySession mathManual;
    private StudySession englishSchedule;
    private StudySession oldNoReflection;

    @BeforeAll
    void setUp() throws Exception {
        resetDatabaseManager();
        System.setProperty("user.home", tempDir.toString());
        AppConfig.set("storage.dataDir", tempDir.toString());
        context = new AppContext();

        math = subject("Math");
        english = subject("English");
        algebra = topic(math, "Algebra");
        reading = topic(english, "Reading");

        LocalDateTime base = LocalDate.now().minusDays(2).atTime(9, 0);
        // Pomodoro/focus (linked session created by service)
        context.getPomodoroService().complete(base, base.plusMinutes(25), Integer.valueOf(math.getId()), Integer.valueOf(algebra.getId()), null,
                PomodoroMode.FOCUS, "pomodoro math", Integer.valueOf(25));
        mathPomodoro = repo.findRecentBySubject(math.getId(), 10).get(0);

        SessionReflection r = new SessionReflection();
        r.setStudySessionId(mathPomodoro.getId());
        r.setStudiedContent("Limits and derivatives");
        r.setAccomplishments("Solved 5 problems");
        r.setDifficulties("Chain rule");
        r.setNextSteps("Practice more");
        context.getSessionReflectionService().save(r);

        // Manual study session
        mathManual = manual(math.getId(), algebra.getId(), null, base.plusDays(1).plusHours(2), 50, "manual notes");

        // Schedule-like session
        Schedule schedule = new Schedule();
        schedule.setSubjectId(Integer.valueOf(english.getId()));
        schedule.setTitle("Class review");
        schedule.setStart(base.plusDays(2).plusHours(1));
        schedule.setEnd(base.plusDays(2).plusHours(1).plusMinutes(30));
        schedule.setNotes("class review schedule");
        int scheduleId = new ScheduleRepository().insert(schedule);
        englishSchedule = manual(english.getId(), reading.getId(), Integer.valueOf(scheduleId), base.plusDays(2).plusHours(1), 30, "class review");

        // Old session without reflection
        oldNoReflection = manual(english.getId(), null, null, LocalDate.now().minusDays(40).atTime(8, 0), 15, "old");
    }

    @Test
    void paginationReturnsTotalsAndReflectionCount() {
        StudySessionQuery q = baseQuery();
        q.setLimit(2);
        q.setOffset(0);
        StudySessionPage page = repo.findPage(q);
        assertEquals(4, page.getTotalCount());
        assertEquals(2, page.getItems().size());
        assertEquals(120, page.getTotalMinutes()); // 25+50+30+15
        assertEquals(1, page.getReflectionCount());
        assertEquals(30.0, page.getAverageMinutes(), 0.001);
        assertEquals(25, page.getReflectionCompletionPercent());
    }

    @Test
    void filterBySubjectTopicTypeReflectionDateAndDuration() {
        StudySessionQuery q = baseQuery();
        q.setSubjectId(Integer.valueOf(math.getId()));
        StudySessionPage mathPage = repo.findPage(q);
        assertEquals(2, mathPage.getTotalCount());
        assertTrue(mathPage.getItems().stream().allMatch(s -> s.getSubjectId().intValue() == math.getId()));

        q = baseQuery();
        q.setSubjectId(Integer.valueOf(math.getId()));
        q.setTopicId(Integer.valueOf(algebra.getId()));
        assertEquals(2, repo.findPage(q).getTotalCount());

        q = baseQuery();
        q.setSourceType("POMODORO");
        StudySessionPage pomo = repo.findPage(q);
        assertEquals(1, pomo.getTotalCount());
        assertEquals(mathPomodoro.getId(), pomo.getItems().get(0).getId());

        q = baseQuery();
        q.setSourceType("SCHEDULE");
        StudySessionPage sched = repo.findPage(q);
        assertEquals(1, sched.getTotalCount());
        assertEquals(englishSchedule.getId(), sched.getItems().get(0).getId());

        q = baseQuery();
        q.setSourceType("MANUAL");
        assertEquals(2, repo.findPage(q).getTotalCount()); // mathManual + oldNoReflection

        q = baseQuery();
        q.setReflectionStatus("WITH");
        StudySessionPage with = repo.findPage(q);
        assertEquals(1, with.getTotalCount());
        assertTrue(with.getItems().get(0).isReflectionPresent());

        q = baseQuery();
        q.setReflectionStatus("WITHOUT");
        assertEquals(3, repo.findPage(q).getTotalCount());

        q = baseQuery();
        q.setFromDate(LocalDate.now().minusDays(3));
        q.setToDate(LocalDate.now().plusDays(1));
        assertEquals(3, repo.findPage(q).getTotalCount()); // excludes old

        q = baseQuery();
        q.setMinMinutes(Integer.valueOf(30));
        q.setMaxMinutes(Integer.valueOf(50));
        StudySessionPage dur = repo.findPage(q);
        assertEquals(2, dur.getTotalCount());
        assertTrue(dur.getItems().stream().allMatch(s -> s.getDurationMinutes() >= 30 && s.getDurationMinutes() <= 50));
    }

    @Test
    void searchMatchesReflectionAndNotesCaseInsensitive() {
        StudySessionQuery q = baseQuery();
        q.setSearch("DERIVATIVES");
        StudySessionPage byReflection = repo.findPage(q);
        assertEquals(1, byReflection.getTotalCount());
        assertEquals(mathPomodoro.getId(), byReflection.getItems().get(0).getId());

        q = baseQuery();
        q.setSearch("chain rule");
        assertEquals(1, repo.findPage(q).getTotalCount());

        q = baseQuery();
        q.setSearch("class review");
        assertEquals(1, repo.findPage(q).getTotalCount());
    }

    @Test
    void sortingAndCombinedFilters() {
        StudySessionQuery q = baseQuery();
        q.setSort(StudySessionQuery.Sort.OLDEST);
        List<StudySession> oldest = repo.findPage(q).getItems();
        assertEquals(oldNoReflection.getId(), oldest.get(0).getId());

        q = baseQuery();
        q.setSort(StudySessionQuery.Sort.LONGEST);
        assertEquals(mathManual.getId(), repo.findPage(q).getItems().get(0).getId());

        q = baseQuery();
        q.setSort(StudySessionQuery.Sort.SHORTEST);
        assertEquals(oldNoReflection.getId(), repo.findPage(q).getItems().get(0).getId());

        q = baseQuery();
        q.setSort(StudySessionQuery.Sort.SUBJECT);
        assertTrue(repo.findPage(q).getItems().get(0).getSubjectName().startsWith("English"));

        q = baseQuery();
        q.setSort(StudySessionQuery.Sort.REFLECTION);
        assertTrue(repo.findPage(q).getItems().get(0).isReflectionPresent());

        // combined
        q = baseQuery();
        q.setSubjectId(Integer.valueOf(math.getId()));
        q.setReflectionStatus("WITHOUT");
        q.setSearch("manual");
        StudySessionPage combined = repo.findPage(q);
        assertEquals(1, combined.getTotalCount());
        assertEquals(mathManual.getId(), combined.getItems().get(0).getId());
    }

    @Test
    void actualTimeStatsNotAffectedByReflectionAndNoDoubleCount() {
        // totals come from study_sessions duration sum; reflection exists only for one session (mathPomodoro)
        StudySessionQuery q = baseQuery();
        q.setSubjectId(Integer.valueOf(math.getId()));
        StudySessionPage page = repo.findPage(q);
        assertEquals(75, page.getTotalMinutes()); // 25 pomodoro + 50 manual
        assertEquals(2, page.getTotalCount());
        // reflection count is at least the one we created in setup; do not assume global mutation
        assertTrue(page.getReflectionCount() >= 1);

        // updating existing reflection must not alter totals
        SessionReflection r = context.getSessionReflectionService().findByStudySessionId(mathPomodoro.getId());
        assertNotNull(r);
        r.setNextSteps("Review tomorrow");
        context.getSessionReflectionService().save(r);
        StudySessionPage after = repo.findPage(q);
        assertEquals(75, after.getTotalMinutes());
        assertEquals(2, after.getTotalCount());
        assertEquals(page.getReflectionCount(), after.getReflectionCount());
    }

    private StudySessionQuery baseQuery() {
        StudySessionQuery q = new StudySessionQuery();
        q.setFromDate(LocalDate.now().minusDays(60));
        q.setToDate(LocalDate.now().plusDays(1));
        q.setLimit(50);
        q.setOffset(0);
        q.setSort(StudySessionQuery.Sort.NEWEST);
        return q;
    }

    private Subject subject(String name) {
        Subject s = new Subject();
        s.setName(name + " " + System.nanoTime());
        context.getSubjectService().save(s);
        return s;
    }

    private SubjectTopic topic(Subject subject, String name) {
        SubjectTopic t = new SubjectTopic();
        t.setSubjectId(subject.getId());
        t.setName(name);
        t.setKind(TopicKind.TOPIC);
        context.getSubjectService().saveTopic(t);
        return t;
    }

    private StudySession manual(int subjectId, Integer topicId, Integer scheduleId, LocalDateTime start, int minutes, String notes) {
        StudySession s = new StudySession();
        s.setSubjectId(Integer.valueOf(subjectId));
        s.setTopicId(topicId);
        s.setScheduleId(scheduleId);
        s.setStart(start);
        s.setEnd(start.plusMinutes(minutes));
        s.setDurationMinutes(minutes);
        s.setNotes(notes);
        int id = repo.insert(s);
        s.setId(id);
        return s;
    }

    private static void resetDatabaseManager() throws Exception {
        java.lang.reflect.Field f = com.studyworkspace.database.DatabaseManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        Object inst = f.get(null);
        if (inst != null) {
            try {
                java.lang.reflect.Field cf = com.studyworkspace.database.DatabaseManager.class.getDeclaredField("connection");
                cf.setAccessible(true);
                java.sql.Connection c = (java.sql.Connection) cf.get(inst);
                if (c != null && !c.isClosed()) c.close();
            } catch (Exception ignored) { }
            f.set(null, null);
        }
    }
}
