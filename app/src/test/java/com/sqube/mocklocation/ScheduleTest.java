package com.sqube.mocklocation;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;

public class ScheduleTest {
    private static final ZoneId Z = ZoneId.of("Asia/Kolkata");
    // 26 December 2026 is a Saturday.
    private static long t(int day, int h, int m) {
        return LocalDateTime.of(2026, 12, day, h, m).atZone(Z).toInstant().toEpochMilli();
    }

    private static Schedule make(int from, int to, int days) {
        Schedule s = new Schedule();
        s.from = from;
        s.to = to;
        s.days = days;
        return s;
    }

    @Test public void onceLaterToday() {
        Schedule s = make(9 * 60, -1, 0);
        s.pickDate(t(26, 8, 0), Z);
        assertEquals(t(26, 9, 0), s.nextStart(t(26, 8, 0), Z));
        assertEquals(-1, s.nextStart(t(26, 9, 0), Z)); // never fires twice
        assertEquals(-1, s.runningStart(t(26, 9, 1), Z));
    }

    @Test public void onceAlreadyPassedMeansTomorrow() {
        Schedule s = make(9 * 60, -1, 0);
        s.pickDate(t(26, 10, 0), Z);
        assertEquals(t(27, 9, 0), s.nextStart(t(26, 10, 0), Z));
    }

    @Test public void onceInsideWindowRunsNow() {
        Schedule s = make(9 * 60, 17 * 60, 0);
        s.pickDate(t(26, 10, 0), Z);
        assertEquals(t(26, 9, 0), s.runningStart(t(26, 10, 0), Z));
        assertEquals(t(26, 17, 0), s.endOf(s.once, Z));
        assertEquals(-1, s.runningStart(t(26, 17, 0), Z));
    }

    @Test public void weekdaysSkipTheWeekend() {
        Schedule s = make(9 * 60, 17 * 60, 0b0011111);
        assertEquals(t(28, 9, 0), s.nextStart(t(26, 8, 0), Z)); // Monday
        assertEquals(-1, s.runningStart(t(26, 10, 0), Z));
        assertEquals(t(28, 9, 0), s.runningStart(t(28, 16, 59), Z));
        assertEquals(t(29, 9, 0), s.nextStart(t(28, 9, 0), Z));
    }

    @Test public void overnight() {
        Schedule s = make(22 * 60, 6 * 60, 1 << 5); // Saturday night
        assertEquals(t(26, 22, 0), s.runningStart(t(27, 5, 59), Z));
        assertEquals(-1, s.runningStart(t(27, 6, 0), Z));
        assertEquals(t(27, 6, 0), s.endOf(t(26, 22, 0), Z));

        Schedule once = make(22 * 60, 6 * 60, 0);
        once.pickDate(t(27, 1, 0), Z);
        assertEquals(t(26, 22, 0), once.runningStart(t(27, 1, 0), Z));
    }

    @Test public void sameDayNextWeek() {
        Schedule s = make(9 * 60, -1, 1 << 5);
        assertEquals(LocalDateTime.of(2027, 1, 2, 9, 0).atZone(Z).toInstant().toEpochMilli(),
                s.nextStart(t(26, 9, 0), Z));
    }
}
