package com.splitter.recurring;

import java.time.LocalDate;

public enum Frequency {
    WEEKLY, MONTHLY;

    /**
     * The date of the n-th occurrence (0 = the start date itself). Always counted from the start date rather
     * than from the previous occurrence, so a bill that starts on Jan 31 lands on Feb 28, then Mar 31 --
     * it does not slide to the 28th for good.
     */
    public LocalDate dateOf(LocalDate start, int occurrence) {
        return switch (this) {
            case WEEKLY -> start.plusWeeks(occurrence);
            case MONTHLY -> start.plusMonths(occurrence);
        };
    }
}
