package com.splitter.common;

import java.util.Locale;

/** Formats paise as a plain rupee string like "174.00", with no floating point anywhere. */
public final class Money {

    private Money() {
    }

    public static String format(long paise) {
        String sign = paise < 0 ? "-" : "";
        long abs = Math.abs(paise);
        return sign + (abs / 100) + "." + String.format(Locale.ROOT, "%02d", abs % 100);
    }
}
