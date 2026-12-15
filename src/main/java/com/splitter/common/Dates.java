package com.splitter.common;

import java.time.ZoneId;

public final class Dates {

    /** "Today" for scheduling and monthly summaries is today in India, whatever timezone the server runs in. */
    public static final ZoneId APP_ZONE = ZoneId.of("Asia/Kolkata");

    private Dates() {
    }
}
