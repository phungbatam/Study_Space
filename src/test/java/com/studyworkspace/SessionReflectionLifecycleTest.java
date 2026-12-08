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
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.model.PomodoroMode;
import com.studyworkspace.model.SessionReflection;
import com.studyworkspace.model.StudySession;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.TopicKind;
import com.studyworkspace.repository.PomodoroSessionRepository;
import com.studyworkspace.repository.SessionReflectionRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.service.ValidationException;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SessionReflectionLifecycleTest {
    @TempDir
    static Path tempDir;
    private AppContext context;
    private final StudySessionRepository sessionRepository = new StudySessionRepository();
    private final SessionReflectionRepository reflectionRepository = new SessionReflectionRepository();
    private final PomodoroSessionRepository pomodoroRepository = new PomodoroSessionRepository();

    @BeforeAll
    void setUp() {
        System.setProperty("user.home", tempDir.toString());
        AppConfig.set("storage.dataDir", tempDir.toString());
        context = new AppContext();
    }

    @Test
    void completeSessionWithoutReflectionPersistsStudySession() {
        Subject subject = subject("NoReflection");
        LocalDateTime start = LocalDateTime.now().minusMinutes(30).withNano(0);
        context.getPomodoroService().complete(start, start.plusMinutes(25), subject.getId(), null, null,
                PomodoroMode.FOCUS, "focus only", Integer.valueOf(25));

        StudySession session = latestSessionForSubject(subject.getId());
        assertNotNull(session);
        assertEquals(25, session.getDurationMinutes());
        assertEquals(Integer.valueOf(25), session.getPlannedDurationMinutes());
        assertNull(reflectionRepository.findByStudySessionId(session.getId()));
        // session is persisted (authoritative source)
        assertEquals(1, sessionRepository.findRecentBySubject(subject.getId(), 10).size());
    }

    @Test
    void completeSessionWithReflection() {
        Subject subject = subject("WithReflection");
        StudySession session = saveManualSession(subject.getId(), null, 40, 45);

        SessionReflection reflection = reflection(session.getId());
        reflection.setStudiedContent("Chapter 1");
        reflection.setConcentrationRating(Integer.valueOf(4));
        reflection.setProductivityRating(Integer.valueOf(5));
        reflection.setDifficultyRating(Integer.valueOf(2));
        reflection.setObjectiveCompleted(Boolean.TRUE);
        context.getSessionReflectionService().save(reflection);

        SessionReflection loaded = context.getSessionReflectionService().findByStudySessionId(session.getId());
        assertNotNull(loaded);
        assertEquals("Chapter 1", loaded.getStudiedContent());
        assertEquals(Integer.valueOf(4), loaded.getConcentrationRating());
        assertTrue(loaded.getObjectiveCompleted().booleanValue());
        assertNotNull(loaded.getCreatedAt());
        assertNotNull(loaded.getUpdatedAt());
    }

    @Test
    void skipReflectionLeavesSessionIntact() {
        Subject subject = subject("Skip");
        StudySession session = saveManualSession(subject.getId(), null, 20, 20);
        // simulate skip/close dialog: no reflection saved
        assertNull(context.getSessionReflectionService().findByStudySessionId(session.getId()));
        StudySession stillThere = sessionRepository.findById(session.getId());
        assertNotNull(stillThere);
        assertEquals(20, stillThere.getDurationMinutes());
    }

    @Test
    void createReflectionLaterAndUpdate() {
        Subject subject = subject("Later");
        StudySession session = saveManualSession(subject.getId(), null, 30, 30);
        assertNull(reflectionRepository.findByStudySessionId(session.getId()));

        SessionReflection reflection = reflection(session.getId());
        reflection.setAccomplishments("Did exercises");
        int id = context.getSessionReflectionService().save(reflection);
        assertTrue(id > 0);

        SessionReflection update = reflection(session.getId());
        update.setAccomplishments("Did more exercises");
        update.setDifficulties("Hard proofs");
        int id2 = context.getSessionReflectionService().save(update);
        assertEquals(id, id2);

        SessionReflection loaded = context.getSessionReflectionService().findByStudySessionId(session.getId());
        assertEquals("Did more exercises", loaded.getAccomplishments());
        assertEquals("Hard proofs", loaded.getDifficulties());
    }

    @Test
    void duplicateReflectionPreventedByUniqueSession() {
        Subject subject = subject("Dup");
        StudySession session = saveManualSession(subject.getId(), null, 15, 15);
        context.getSessionReflectionService().save(reflection(session.getId()));
        // second save updates same row, no duplicate
        SessionReflection second = reflection(session.getId());
        second.setStudiedContent("updated");
        context.getSessionReflectionService().save(second);

        int count = countReflectionsForSession(session.getId());
        assertEquals(1, count);
        assertEquals("updated", context.getSessionReflectionService().findByStudySessionId(session.getId()).getStudiedContent());
    }

    @Test
    void invalidRatingRejected() {
        Subject subject = subject("BadRating");
        StudySession session = saveManualSession(subject.getId(), null, 10, 10);
        SessionReflection bad = reflection(session.getId());
        bad.setConcentrationRating(Integer.valueOf(6));
        assertThrows(ValidationException.class, () -> context.getSessionReflectionService().save(bad));
        assertNull(reflectionRepository.findByStudySessionId(session.getId()));
    }

    @Test
    void reflectionForMissingSessionRejected() {
        SessionReflection bad = reflection(99999999);
        assertThrows(ValidationException.class, () -> context.getSessionReflectionService().save(bad));
    }

    @Test
    void historicalSessionWithoutReflectionRemainsValid() {
        Subject subject = subject("Historical");
        StudySession session = new StudySession();
        session.setSubjectId(subject.getId());
        session.setStart(LocalDateTime.now().minusDays(30));
        session.setEnd(LocalDateTime.now().minusDays(30).plusMinutes(50));
        session.setDurationMinutes(50);
        session.setNotes("old session");
        int id = sessionRepository.insert(session);
        assertTrue(id > 0);
        StudySession loaded = sessionRepository.findById(id);
        assertNotNull(loaded);
        assertNull(loaded.getPlannedDurationMinutes());
        assertNull(context.getSessionReflectionService().findByStudySessionId(id));
        // can add reflection later
        SessionReflection r = reflection(id);
        r.setNextSteps("review");
        context.getSessionReflectionService().save(r);
        assertEquals("review", context.getSessionReflectionService().findByStudySessionId(id).getNextSteps());
    }

    @Test
    void pomodoroFocusNotDuplicatedAndLinkedSessionPersists() {
        Subject subject = subject("PomodoroLink");
        LocalDateTime start = LocalDateTime.now().minusMinutes(60).withNano(0);
        int beforePomodoros = pomodoroRepository.findRecent(1000).size();
        int beforeSessions = countSessionsForSubject(subject.getId());

        context.getPomodoroService().complete(start, start.plusMinutes(25), subject.getId(), null, null,
                PomodoroMode.FOCUS, "pomo", Integer.valueOf(25));

        int afterPomodoros = pomodoroRepository.findRecent(1000).size();
        int afterSessions = countSessionsForSubject(subject.getId());
        assertEquals(beforePomodoros + 1, afterPomodoros);
        assertEquals(beforeSessions + 1, afterSessions); // exactly one linked study session
    }

    @Test
    void reflectionOperationsDoNotChangeStudyAnalytics() {
        Subject subject = subject("AnalyticsStable");
        SubjectTopic topic = new SubjectTopic();
        topic.setSubjectId(subject.getId());
        topic.setName("T");
        topic.setKind(TopicKind.TOPIC);
        context.getSubjectService().saveTopic(topic);

        StudySession session = saveManualSession(subject.getId(), topic.getId(), 45, 45);
        long before = context.getStudyAnalyticsService().totalMinutes(LocalDate.now().minusDays(1), LocalDate.now().plusDays(1),
                Integer.valueOf(subject.getId()), Integer.valueOf(topic.getId()));

        SessionReflection reflection = reflection(session.getId());
        reflection.setStudiedContent("notes");
        reflection.setConcentrationRating(Integer.valueOf(3));
        context.getSessionReflectionService().save(reflection);
        reflection.setStudiedContent("updated");
        context.getSessionReflectionService().save(reflection);
        context.getSessionReflectionService().deleteByStudySessionId(session.getId());

        long after = context.getStudyAnalyticsService().totalMinutes(LocalDate.now().minusDays(1), LocalDate.now().plusDays(1),
                Integer.valueOf(subject.getId()), Integer.valueOf(topic.getId()));
        assertEquals(before, after);
        assertTrue(after >= 45);
    }

    @Test
    void foreignKeyAndCascadeDelete() {
        Subject subject = subject("Cascade");
        StudySession session = saveManualSession(subject.getId(), null, 10, 10);
        context.getSessionReflectionService().save(reflection(session.getId()));
        assertNotNull(reflectionRepository.findByStudySessionId(session.getId()));

        // delete session row directly; reflection should cascade
        DatabaseManager.get().inTransaction(connection -> {
            try (java.sql.PreparedStatement ps = connection.prepareStatement("DELETE FROM study_sessions WHERE id = ?")) {
                ps.setInt(1, session.getId());
                ps.executeUpdate();
            }
        });
        assertNull(reflectionRepository.findByStudySessionId(session.getId()));
    }

    @Test
    void persistenceAcrossNewContext() {
        Subject subject = subject("Restart");
        StudySession session = saveManualSession(subject.getId(), null, 33, 35);
        SessionReflection reflection = reflection(session.getId());
        reflection.setAdditionalNotes("persist me");
        reflection.setDifficultyRating(Integer.valueOf(4));
        context.getSessionReflectionService().save(reflection);

        // new context points to same temp DB
        AppContext reopened = new AppContext();
        SessionReflection loaded = reopened.getSessionReflectionService().findByStudySessionId(session.getId());
        assertNotNull(loaded);
        assertEquals("persist me", loaded.getAdditionalNotes());
        assertEquals(Integer.valueOf(4), loaded.getDifficultyRating());
        StudySession loadedSession = new StudySessionRepository().findById(session.getId());
        assertNotNull(loadedSession);
        assertEquals(33, loadedSession.getDurationMinutes());
    }

    private Subject subject(String name) {
        Subject s = new Subject();
        s.setName(name + " " + System.nanoTime());
        context.getSubjectService().save(s);
        return s;
    }

    private StudySession saveManualSession(int subjectId, Integer topicId, int minutes, int planned) {
        StudySession session = new StudySession();
        session.setSubjectId(subjectId);
        session.setTopicId(topicId);
        session.setStart(LocalDateTime.now().minusMinutes(minutes).withNano(0));
        session.setEnd(LocalDateTime.now().withNano(0));
        session.setDurationMinutes(minutes);
        session.setPlannedDurationMinutes(Integer.valueOf(planned));
        session.setNotes("manual");
        int id = sessionRepository.insert(session);
        session.setId(id);
        return session;
    }

    private StudySession latestSessionForSubject(int subjectId) {
        List<StudySession> all = sessionRepository.findRecentBySubject(subjectId, 20);
        return all.isEmpty() ? null : all.get(0);
    }

    private static SessionReflection reflection(int sessionId) {
        SessionReflection r = new SessionReflection();
        r.setStudySessionId(sessionId);
        return r;
    }

    private int countReflectionsForSession(int sessionId) {
        return DatabaseManager.get().inTransaction(connection -> {
            try (java.sql.PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM session_reflections WHERE study_session_id=?")) {
                ps.setInt(1, sessionId);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    private int countSessionsForSubject(int subjectId) {
        return DatabaseManager.get().inTransaction(connection -> {
            try (java.sql.PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM study_sessions WHERE subject_id=?")) {
                ps.setInt(1, subjectId);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }
}
