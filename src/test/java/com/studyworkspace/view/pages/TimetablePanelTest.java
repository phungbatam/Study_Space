package com.studyworkspace.view.pages;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.studyworkspace.model.Timetable;

class TimetablePanelTest {
    @Test
    void weekRangeRunsMondayToSunday() {
        LocalDate wednesday = LocalDate.of(2026, 12, 2);
        LocalDate[] range = TimetablePanel.visibleRange(wednesday, TimetablePanel.WEEK_MODE);
        assertEquals(DayOfWeek.MONDAY, range[0].getDayOfWeek());
        assertEquals(wednesday.minusDays(2), range[0]);
        assertEquals(range[0].plusDays(6), range[1]);
        assertEquals(DayOfWeek.SUNDAY, range[1].getDayOfWeek());
    }

    @Test
    void dayRangeContainsOnlySelectedDate() {
        LocalDate day = LocalDate.of(2026, 12, 3);
        LocalDate[] range = TimetablePanel.visibleRange(day, TimetablePanel.DAY_MODE);
        assertEquals(day, range[0]);
        assertEquals(day, range[1]);
    }

    @Test
    void monthRangeCoversFullGrid() {
        LocalDate[] range = TimetablePanel.visibleRange(
                LocalDate.of(2026, 12, 3), TimetablePanel.MONTH_MODE);
        assertEquals(42, range[1].toEpochDay() - range[0].toEpochDay() + 1);
        assertEquals(DayOfWeek.MONDAY, range[0].getDayOfWeek());
        assertEquals(DayOfWeek.SUNDAY, range[1].getDayOfWeek());
    }

    @Test
    void modeLabelsDescribeViews() {
        assertEquals("Week view", TimetablePanel.modeName(TimetablePanel.WEEK_MODE));
        assertEquals("Day view", TimetablePanel.modeName(TimetablePanel.DAY_MODE));
        assertEquals("Month view", TimetablePanel.modeName(TimetablePanel.MONTH_MODE));
    }

    @Test
    void modeIndicesMatchSegmentedControlOrder() {
        assertEquals(0, TimetablePanel.indexForMode(TimetablePanel.WEEK_MODE));
        assertEquals(1, TimetablePanel.indexForMode(TimetablePanel.DAY_MODE));
        assertEquals(2, TimetablePanel.indexForMode(TimetablePanel.MONTH_MODE));
        assertEquals(TimetablePanel.WEEK_MODE, TimetablePanel.modeForIndex(0));
        assertEquals(TimetablePanel.DAY_MODE, TimetablePanel.modeForIndex(1));
        assertEquals(TimetablePanel.MONTH_MODE, TimetablePanel.modeForIndex(2));
    }

    @Test
    void navigationMovesByTheVisiblePeriod() {
        LocalDate date = LocalDate.of(2027, 1, 31);
        assertEquals(LocalDate.of(2027, 2, 7),
                TimetablePanel.shiftDate(date, TimetablePanel.WEEK_MODE, 1));
        assertEquals(LocalDate.of(2027, 2, 1),
                TimetablePanel.shiftDate(date, TimetablePanel.DAY_MODE, 1));
        assertEquals(LocalDate.of(2027, 2, 28),
                TimetablePanel.shiftDate(date, TimetablePanel.MONTH_MODE, 1));
    }

    @Test
    void statusExplainsSchedulesWithoutAnActiveTimetable() {
        String status = TimetablePanel.statusText(null, 2, 1);
        assertTrue(status.contains("No active timetable"));
        assertTrue(status.contains("showing all schedules"));
        assertTrue(status.contains("2 classes"));
        assertTrue(status.contains("1 event"));
    }

    @Test
    void statusNamesTheActiveTimetableAndCounts() {
        Timetable timetable = new Timetable();
        timetable.setName("Spring term");
        String status = TimetablePanel.statusText(timetable, 1, 0);
        assertTrue(status.contains("Spring term"));
        assertTrue(status.contains("1 class"));
    }

    @Test
    void initialScrollUsesCurrentTimeOnlyWhenTodayIsVisible() {
        LocalTime now = LocalTime.of(14, 30);
        assertEquals(8 * 60, TimetablePanel.initialScrollMinute(false, now));
        assertEquals(14 * 60 + 30, TimetablePanel.initialScrollMinute(true, now));
    }

    @Test
    void overlappingEventsShareColumnsAndSequentialEventsDoNot() {
        List<long[]> overlap = new ArrayList<long[]>();
        overlap.add(new long[] { 540, 600 });
        overlap.add(new long[] { 570, 630 });
        overlap.add(new long[] { 600, 660 });
        List<TimetablePanel.ColumnSpan> spans = TimetablePanel.assignColumns(overlap);
        assertEquals(2, spans.get(0).columns);
        assertEquals(2, spans.get(1).columns);
        assertEquals(2, spans.get(2).columns);
        assertEquals(0, spans.get(0).column);
        assertEquals(1, spans.get(1).column);
        assertEquals(0, spans.get(2).column);

        List<long[]> sequential = new ArrayList<long[]>();
        sequential.add(new long[] { 540, 600 });
        sequential.add(new long[] { 600, 660 });
        List<TimetablePanel.ColumnSpan> sequentialSpans = TimetablePanel.assignColumns(sequential);
        assertEquals(1, sequentialSpans.get(0).columns);
        assertEquals(1, sequentialSpans.get(1).columns);
    }
}
