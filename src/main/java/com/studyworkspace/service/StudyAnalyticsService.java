package com.studyworkspace.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.studyworkspace.model.StudyTimePoint;
import com.studyworkspace.model.TopicStudyStats;
import com.studyworkspace.repository.StudySessionRepository;

public class StudyAnalyticsService {
    private final StudySessionRepository sessionRepository;

    public StudyAnalyticsService(StudySessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    public List<TopicStudyStats> topicStats(LocalDate from, LocalDate to, Integer subjectId) {
        return sessionRepository.topicStudyStats(from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay().minusNanos(1), subjectId, null);
    }

    public TopicStudyStats topicStats(int topicId, LocalDate from, LocalDate to) {
        List<TopicStudyStats> list = sessionRepository.topicStudyStats(from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay().minusNanos(1), null, Integer.valueOf(topicId));
        return list.isEmpty() ? emptyTopic(topicId) : list.get(0);
    }

    public List<TopicStudyStats> subjectTopicBreakdown(int subjectId, LocalDate from, LocalDate to) {
        return topicStats(from, to, Integer.valueOf(subjectId));
    }

    public List<StudyTimePoint> dailySeries(LocalDate from, LocalDate to, Integer subjectId, Integer topicId) {
        return sessionRepository.studyTimeSeries(from, to, subjectId, topicId, "day");
    }

    public List<StudyTimePoint> weeklySeries(LocalDate from, LocalDate to, Integer subjectId, Integer topicId) {
        return sessionRepository.studyTimeSeries(from, to, subjectId, topicId, "week");
    }

    public List<StudyTimePoint> monthlySeries(LocalDate from, LocalDate to, Integer subjectId, Integer topicId) {
        return sessionRepository.studyTimeSeries(from, to, subjectId, topicId, "month");
    }

    public long totalMinutes(LocalDate from, LocalDate to, Integer subjectId, Integer topicId) {
        LocalDateTime f = from == null ? null : from.atStartOfDay();
        LocalDateTime t = to == null ? null : to.plusDays(1).atStartOfDay().minusNanos(1);
        List<TopicStudyStats> rows = sessionRepository.topicStudyStats(f, t, subjectId, topicId);
        long sum = 0;
        for (TopicStudyStats row : rows) sum += row.getTotalMinutes();
        return sum;
    }

    private static TopicStudyStats emptyTopic(int topicId) {
        TopicStudyStats s = new TopicStudyStats();
        s.setTopicId(topicId);
        return s;
    }
}
