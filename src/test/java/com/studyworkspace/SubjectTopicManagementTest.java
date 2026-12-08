package com.studyworkspace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.model.Goal;
import com.studyworkspace.model.PomodoroMode;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectStatus;
import com.studyworkspace.model.SubjectTopic;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TopicKind;
import com.studyworkspace.model.TopicStatus;
import com.studyworkspace.service.SubjectService;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SubjectTopicManagementTest {
    @TempDir
    static Path tempDir;

    private AppContext context;

    @BeforeAll
    void setUp() throws Exception {
        System.setProperty("user.home", tempDir.toString());
        AppConfig.set("storage.dataDir", tempDir.toString());
        context = new AppContext();
    }

    @AfterAll
    void tearDown() {
        // context holds shared app state for this test class
    }

    @Test
    void subjectCrudPersistsExtendedFields() {
        Subject subject = new Subject();
        subject.setName("Math");
        subject.setDescription("Core math");
        subject.setColor("#112233");
        subject.setIcon("calculator");
        subject.setTeacher("Ada");
        subject.setObjectives("Master algebra");
        subject.setStartDate(LocalDate.of(2026, 1, 1));
        subject.setTargetDate(LocalDate.of(2026, 6, 1));
        subject.setStatus(SubjectStatus.ACTIVE);
        subject.setSortOrder(3);
        context.getSubjectService().save(subject);

        Subject loaded = context.getSubjectService().findById(subject.getId());
        assertEquals("Math", loaded.getName());
        assertEquals("Core math", loaded.getDescription());
        assertEquals("#112233", loaded.getColor());
        assertEquals("calculator", loaded.getIcon());
        assertEquals("Ada", loaded.getTeacher());
        assertEquals("Master algebra", loaded.getObjectives());
        assertEquals(LocalDate.of(2026, 1, 1), loaded.getStartDate());
        assertEquals(LocalDate.of(2026, 6, 1), loaded.getTargetDate());
        assertEquals(SubjectStatus.ACTIVE, loaded.getStatus());
        assertEquals(3, loaded.getSortOrder());

        loaded.setName("Math Advanced");
        loaded.setStatus(SubjectStatus.COMPLETED);
        context.getSubjectService().save(loaded);
        Subject updated = context.getSubjectService().findById(subject.getId());
        assertEquals("Math Advanced", updated.getName());
        assertEquals(SubjectStatus.COMPLETED, updated.getStatus());

        context.getSubjectService().delete(subject.getId());
        assertTrue(context.getSubjectService().findAll().stream().noneMatch(s -> s.getId() == subject.getId()));
    }

    @Test
    void topicCrudHierarchyAndOrdering() {
        Subject subject = newSubject("Physics");
        SubjectTopic chapter = new Topic(subject.getId(), null, "Mechanics", TopicKind.CHAPTER);
        context.getSubjectService().saveTopic(chapter);
        SubjectTopic topic = new Topic(subject.getId(), chapter.getId(), "Newton", TopicKind.TOPIC);
        topic.setDescription("Laws of motion");
        topic.setObjectives("Understand F=ma");
        topic.setEstimatedMinutes(Integer.valueOf(90));
        context.getSubjectService().saveTopic(topic);
        SubjectTopic subtopic = new Topic(subject.getId(), topic.getId(), "Second law", TopicKind.SUBTOPIC);
        context.getSubjectService().saveTopic(subtopic);

        List<SubjectTopic> topics = context.getSubjectService().topics(subject.getId());
        SubjectTopic loadedTopic = topics.stream().filter(t -> t.getId() == topic.getId()).findFirst().orElse(null);
        assertNotNull(loadedTopic);
        assertEquals("Newton", loadedTopic.getName());
        assertEquals(TopicKind.TOPIC, loadedTopic.getKind());
        assertEquals(Integer.valueOf(chapter.getId()), loadedTopic.getParentId());
        assertEquals("Laws of motion", loadedTopic.getDescription());
        assertEquals("Understand F=ma", loadedTopic.getObjectives());
        assertEquals(Integer.valueOf(90), loadedTopic.getEstimatedMinutes());
        assertEquals(TopicStatus.NOT_STARTED, loadedTopic.getStatus());

        SubjectTopic chapter2 = new Topic(subject.getId(), null, "Optics", TopicKind.CHAPTER);
        context.getSubjectService().saveTopic(chapter2);
        context.getSubjectService().reorderTopics(Arrays.asList(chapter2.getId(), chapter.getId()));
        List<SubjectTopic> reordered = context.getSubjectService().topics(subject.getId());
        assertEquals(chapter2.getId(), reordered.stream().filter(t -> t.getParentId() == null).findFirst().get().getId());

        // update leaf status/progress; parent rollup is validated in aggregation test
        subtopic.setStatus(TopicStatus.IN_PROGRESS);
        subtopic.setProgress(40);
        context.getSubjectService().saveTopic(subtopic);
        SubjectTopic updated = context.getSubjectService().findTopic(subtopic.getId());
        assertEquals(TopicStatus.IN_PROGRESS, updated.getStatus());
        assertEquals(40, updated.getProgress());
        SubjectTopic parentAfter = context.getSubjectService().findTopic(topic.getId());
        assertEquals("Newton", parentAfter.getName());
        assertEquals(TopicStatus.IN_PROGRESS, parentAfter.getStatus()); // rolled up from child
        assertEquals(40, parentAfter.getProgress());

        context.getSubjectService().deleteTopic(chapter.getId());
        List<SubjectTopic> afterDelete = context.getSubjectService().topics(subject.getId());
        assertTrue(afterDelete.stream().noneMatch(t -> t.getId() == chapter.getId()));
        assertTrue(afterDelete.stream().noneMatch(t -> t.getId() == topic.getId())); // cascade
        assertTrue(afterDelete.stream().anyMatch(t -> t.getId() == chapter2.getId()));
    }

    @Test
    void topicStatusAndProgressAggregation() {
        Subject subject = newSubject("Chemistry");
        SubjectTopic chapter = new Topic(subject.getId(), null, "Organic", TopicKind.CHAPTER);
        context.getSubjectService().saveTopic(chapter);
        SubjectTopic t1 = new Topic(subject.getId(), chapter.getId(), "Alkanes", TopicKind.TOPIC);
        context.getSubjectService().saveTopic(t1);
        SubjectTopic t2 = new Topic(subject.getId(), chapter.getId(), "Alkenes", TopicKind.TOPIC);
        context.getSubjectService().saveTopic(t2);

        t1.setStatus(TopicStatus.COMPLETED);
        t1.setProgress(100);
        context.getSubjectService().saveTopic(t1);
        SubjectTopic done = context.getSubjectService().findTopic(t1.getId());
        assertEquals(TopicStatus.COMPLETED, done.getStatus());
        assertEquals(100, done.getProgress());
        assertNotNull(done.getCompletedAt());

        context.getSubjectService().recalculateSubjectProgress(subject.getId());
        SubjectTopic parent = context.getSubjectService().findTopic(chapter.getId());
        assertEquals(50, parent.getProgress());
        assertEquals(TopicStatus.IN_PROGRESS, parent.getStatus());

        t2.setStatus(TopicStatus.COMPLETED);
        t2.setProgress(100);
        context.getSubjectService().saveTopic(t2);
        context.getSubjectService().recalculateSubjectProgress(subject.getId());
        SubjectTopic parentDone = context.getSubjectService().findTopic(chapter.getId());
        assertEquals(100, parentDone.getProgress());
        assertEquals(TopicStatus.COMPLETED, parentDone.getStatus());

        SubjectService.SubjectTopicProgress progress = context.getSubjectService().subjectProgress(subject.getId());
        assertEquals(3, progress.getTotal());
        assertEquals(3, progress.getCompleted());
        assertEquals(100, progress.getPercent());
    }

    @Test
    void taskGoalAndFocusSessionLinkToTopic() {
        Subject subject = newSubject("History");
        SubjectTopic topic = new Topic(subject.getId(), null, "WW2", TopicKind.TOPIC);
        context.getSubjectService().saveTopic(topic);

        Task task = new Task();
        task.setTitle("Read chapter");
        task.setSubjectId(subject.getId());
        task.setTopicId(topic.getId());
        context.getTaskService().save(task);
        Task loadedTask = context.getTaskService().findById(task.getId());
        assertEquals(Integer.valueOf(subject.getId()), loadedTask.getSubjectId());
        assertEquals(Integer.valueOf(topic.getId()), loadedTask.getTopicId());
        assertEquals("WW2", loadedTask.getTopicName());

        Goal goal = new Goal();
        goal.setName("Finish WW2");
        goal.setSubjectId(subject.getId());
        goal.setTopicId(topic.getId());
        context.getGoalService().save(goal);
        Goal loadedGoal = context.getGoalService().findAll().stream().filter(g -> g.getId() == goal.getId()).findFirst().orElse(null);
        assertNotNull(loadedGoal);
        assertEquals(Integer.valueOf(topic.getId()), loadedGoal.getTopicId());
        assertEquals("WW2", loadedGoal.getTopicName());

        LocalDateTime start = LocalDateTime.now().minusMinutes(30).withSecond(0).withNano(0);
        context.getPomodoroService().complete(start, start.plusMinutes(25), subject.getId(), topic.getId(), task.getId(), PomodoroMode.FOCUS, "study");
        assertTrue(context.getPomodoroService().recent(10).stream()
                .anyMatch(s -> Integer.valueOf(topic.getId()).equals(s.getTopicId()) && "WW2".equals(s.getTopicName())));
    }

    @Test
    void mergeMovesTopicsAndClearsSourceLinks() {
        Subject source = newSubject("Source");
        Subject target = newSubject("Target");
        SubjectTopic topic = new Topic(source.getId(), null, "Chapter 1", TopicKind.CHAPTER);
        context.getSubjectService().saveTopic(topic);
        Task task = new Task();
        task.setTitle("Linked");
        task.setSubjectId(source.getId());
        task.setTopicId(topic.getId());
        context.getTaskService().save(task);

        context.getSubjectService().merge(source.getId(), target.getId());

        assertTrue(context.getSubjectService().topics(target.getId()).stream().anyMatch(t -> t.getId() == topic.getId()));
        Task moved = context.getTaskService().findById(task.getId());
        assertEquals(Integer.valueOf(target.getId()), moved.getSubjectId());
        // source topic link cleared because topic moved to target but task's topic belonged to source context
        // after merge topic belongs to target; we clear source topic links then merge subject refs
        assertNull(moved.getTopicId());
    }

    private Subject newSubject(String name) {
        Subject subject = new Subject();
        subject.setName(name + " " + System.nanoTime());
        context.getSubjectService().save(subject);
        return subject;
    }

    private static SubjectTopic newTopic(int subjectId, Integer parentId, String name, TopicKind kind) {
        SubjectTopic t = new SubjectTopic();
        t.setSubjectId(subjectId);
        t.setParentId(parentId);
        t.setName(name);
        t.setKind(kind);
        return t;
    }

    // helper class-like factory to keep tests compact
    private static final class Topic extends SubjectTopic {
        Topic(int subjectId, Integer parentId, String name, TopicKind kind) {
            setSubjectId(subjectId);
            setParentId(parentId);
            setName(name);
            setKind(kind);
        }
    }
}
