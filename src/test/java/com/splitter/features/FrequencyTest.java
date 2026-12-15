package com.splitter.features;

import com.splitter.recurring.Frequency;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FrequencyTest {

    @Test
    void weeklyAddsSevenDaysEachTime() {
        LocalDate start = LocalDate.of(2026, 12, 14);
        assertEquals(start, Frequency.WEEKLY.dateOf(start, 0));
        assertEquals(LocalDate.of(2026, 12, 21), Frequency.WEEKLY.dateOf(start, 1));
        assertEquals(LocalDate.of(2027, 1, 4), Frequency.WEEKLY.dateOf(start, 3));
    }

    @Test
    void monthlyFromTheThirtyFirstClampsButDoesNotDrift() {
        LocalDate start = LocalDate.of(2026, 1, 31);
        assertEquals(LocalDate.of(2026, 2, 28), Frequency.MONTHLY.dateOf(start, 1));
        // March is back on the 31st: counting from the start date, not from February 28.
        assertEquals(LocalDate.of(2026, 3, 31), Frequency.MONTHLY.dateOf(start, 2));
        assertEquals(LocalDate.of(2026, 4, 30), Frequency.MONTHLY.dateOf(start, 3));
        assertEquals(LocalDate.of(2027, 1, 31), Frequency.MONTHLY.dateOf(start, 12));
    }

    @Test
    void monthlyHandlesLeapYears() {
        assertEquals(LocalDate.of(2028, 2, 29), Frequency.MONTHLY.dateOf(LocalDate.of(2028, 1, 31), 1));
    }
}
