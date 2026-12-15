package com.splitter.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MoneyTest {

    @Test
    void formatsPaiseAsRupeesWithTwoDecimals() {
        assertEquals("0.00", Money.format(0));
        assertEquals("0.05", Money.format(5));
        assertEquals("1.00", Money.format(100));
        assertEquals("174.00", Money.format(17400));
        assertEquals("250.50", Money.format(25050));
        assertEquals("1234567.89", Money.format(123456789));
    }

    @Test
    void keepsTheSign() {
        assertEquals("-99.50", Money.format(-9950));
        assertEquals("-0.01", Money.format(-1));
    }
}
