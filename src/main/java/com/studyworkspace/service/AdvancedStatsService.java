package com.studyworkspace.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.studyworkspace.model.AdvancedStats;
import com.studyworkspace.model.DailyStats;
import com.studyworkspace.model.PomodoroSession;
import com.studyworkspace.model.Subject;
import com.studyworkspace.model.SubjectStats;
import com.studyworkspace.model.Tag;
import com.studyworkspace.model.TagStat;
import com.studyworkspace.model.Task;
import com.studyworkspace.model.TaskStatus;
import com.studyworkspace.repository.PomodoroSessionRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.repository.SubjectRepository;
import com.studyworkspace.repository.TagRepository;
import com.studyworkspace.repository.TaskRepository;
import com.studyworkspace.utils.DateUtils;

public class AdvancedStatsService {
    private final StudySessionRepository sessionRepository;
    private final PomodoroSessionRepository pomodoroRepository;
    private final TaskRepository taskRepository;
    private final SubjectRepository subjectRepository;
    private final TagRepository tagRepository;

    public AdvancedStatsService(StudySessionRepository sessionRepository,
                                PomodoroSessionRepository pomodoroRepository,
                                TaskRepository taskRepository, SubjectRepository subjectRepository,
                                TagRepository tagRepository) {
        this.sessionRepository = sessionRepository;
        this.pomodoroRepository = pomodoroRepository;
        this.taskRepository = taskRepository;
        this.subjectRepository = subjectRepository;
        this.tagRepository = tagRepository;
    }

    public AdvancedStats report(int days) {
        int span = Math.max(1, Math.min(365, days));
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(span - 1L);
        AdvancedStats stats = new AdvancedStats();
        stats.setFrom(from);
        stats.setTo(today);

        Map<LocalDate, DailyStats> byDay = new LinkedHashMap<LocalDate, DailyStats>();
        for (int i = 0; i < span; i++) {
            LocalDate date = from.plusDays(i);
            DailyStats day = new DailyStats();
            day.setDate(date);
            byDay.put(date, day);
        }

        List<com.studyworkspace.model.StudySession> sessions = sessionRepository.findBetween(
                DateUtils.startOfDay(from), DateUtils.endOfDay(today));
        for (com.studyworkspace.model.StudySession session : sessions) {
            LocalDate date = session.getStart() == null ? null : session.getStart().toLocalDate();
            DailyStats day = date == null ? null : byDay.get(date);
            if (day != null) {
                day.setStudyMinutes(day.getStudyMinutes() + session.getDurationMinutes());
                day.setSessions(day.getSessions() + 1);
            }
        }

        List<Task> tasks = taskRepository.findAll();
        int completed = 0;
        for (Task task : tasks) {
            LocalDateTime completedAt = task.getCompletedAt();
            if (completedAt == null || task.getStatus() != TaskStatus.COMPLETED) {
                continue;
            }
            LocalDate date = completedAt.toLocalDate();
            DailyStats day = byDay.get(date);
            if (day != null) {
                day.setTasksCompleted(day.getTasksCompleted() + 1);
                completed++;
            }
        }

        int totalMinutes = 0;
        int totalSessions = 0;
        int best = 0;
        for (DailyStats day : byDay.values()) {
            stats.getDays().add(day);
            totalMinutes += day.getStudyMinutes();
            totalSessions += day.getSessions();
            best = Math.max(best, day.getStudyMinutes());
        }
        stats.setTotalStudyMinutes(totalMinutes);
        stats.setTotalSessions(totalSessions);
        stats.setTasksCompleted(completed);
        stats.setAverageDailyMinutes(totalMinutes / span);
        stats.setBestDayMinutes(best);

        int streak = 0;
        for (int i = span - 1; i >= 0; i--) {
            DailyStats day = byDay.get(today.minusDays(i));
            if (day != null && day.getStudyMinutes() > 0) {
                streak++;
            } else if (i != span - 1) {
                break;
            }
        }
        stats.setStreakDays(streak);

        Map<Integer, SubjectStats> subjectMap = new HashMap<Integer, SubjectStats>();
        for (Subject subject : subjectRepository.findAll()) {
            SubjectStats subjectStats = new SubjectStats();
            subjectStats.setSubjectId(subject.getId());
            subjectStats.setSubjectName(subject.getName());
            subjectMap.put(subject.getId(), subjectStats);
            stats.getSubjects().add(subjectStats);
        }
        for (Task task : tasks) {
            SubjectStats subjectStats = task.getSubjectId() == null ? null : subjectMap.get(task.getSubjectId());
            if (subjectStats != null) {
                subjectStats.setTotalTasks(subjectStats.getTotalTasks() + 1);
                if (task.getStatus() == TaskStatus.COMPLETED) {
                    subjectStats.setCompletedTasks(subjectStats.getCompletedTasks() + 1);
                }
            }
        }
        for (com.studyworkspace.model.StudySession session : sessions) {
            SubjectStats subjectStats = session.getSubjectId() == null ? null : subjectMap.get(session.getSubjectId());
            if (subjectStats != null) {
                subjectStats.setTotalSessions(subjectStats.getTotalSessions() + 1);
                subjectStats.setTotalMinutes(subjectStats.getTotalMinutes() + session.getDurationMinutes());
            }
        }
        for (SubjectStats subjectStats : stats.getSubjects()) {
            int total = subjectStats.getTotalTasks();
            subjectStats.setProgress(total == 0 ? 0 : (int) Math.round(subjectStats.getCompletedTasks() * 100.0 / total));
        }

        Map<Integer, Set<Integer>> taskTags = new HashMap<Integer, Set<Integer>>();
        for (Task task : tasks) {
            Set<Integer> ids = new HashSet<Integer>();
            for (Tag tag : tagRepository.findForTask(task.getId())) {
                ids.add(tag.getId());
            }
            taskTags.put(task.getId(), ids);
        }
        Map<Integer, Integer> tagMinutes = new HashMap<Integer, Integer>();
        List<PomodoroSession> pomodoros = pomodoroRepository.findBetween(
                DateUtils.startOfDay(from), DateUtils.endOfDay(today));
        for (PomodoroSession pomodoro : pomodoros) {
            if (pomodoro.getTaskId() == null || pomodoro.getMode() != com.studyworkspace.model.PomodoroMode.FOCUS) {
                continue;
            }
            Set<Integer> ids = taskTags.get(pomodoro.getTaskId());
            if (ids == null) {
                continue;
            }
            for (Integer id : ids) {
                tagMinutes.put(id, tagMinutes.getOrDefault(id, 0) + pomodoro.getDurationMinutes());
            }
        }
        for (Tag tag : tagRepository.findAll()) {
            TagStat tagStat = new TagStat();
            tagStat.setTagId(tag.getId());
            tagStat.setName(tag.getName());
            tagStat.setColor(tag.getColor());
            int taskCount = tagRepository.taskCount(tag.getId());
            int documentCount = tagRepository.documentCount(tag.getId());
            tagStat.setItems(taskCount + documentCount);
            tagStat.setTaskCount(taskCount);
            tagStat.setDocumentCount(documentCount);
            tagStat.setStudyMinutes(tagMinutes.getOrDefault(tag.getId(), 0));
            stats.getTags().add(tagStat);
        }
        return stats;
    }

    public List<DailyStats> daily(int days) {
        return report(days).getDays();
    }
}
