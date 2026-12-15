package com.splitter.common;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvWriterTest {

    @Test
    void startsWithByteOrderMarkSoExcelReadsUtf8() {
        byte[] bytes = new CsvWriter().row("a").toBytes();
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
    }

    @Test
    void writesRowsWithWindowsLineEndings() {
        String text = new String(new CsvWriter().row("a", "b").row("c", "d").toBytes(), StandardCharsets.UTF_8);
        assertEquals("﻿a,b\r\nc,d\r\n", text);
    }

    @Test
    void quotesCellsWithCommasQuotesAndNewlines() {
        assertEquals("plain", CsvWriter.quote("plain"));
        assertEquals("\"Dinner, drinks\"", CsvWriter.quote("Dinner, drinks"));
        assertEquals("\"say \"\"hi\"\"\"", CsvWriter.quote("say \"hi\""));
        assertEquals("\"two\nlines\"", CsvWriter.quote("two\nlines"));
        assertEquals("", CsvWriter.quote(null));
    }

    @Test
    void defusesSpreadsheetFormulas() {
        assertEquals("'=HYPERLINK(\"http://evil\")", CsvWriter.safe("=HYPERLINK(\"http://evil\")"));
        assertEquals("'+1+1", CsvWriter.safe("+1+1"));
        assertEquals("'-2+3", CsvWriter.safe("-2+3"));
        assertEquals("'@SUM(A1)", CsvWriter.safe("@SUM(A1)"));
    }

    @Test
    void leavesOrdinaryTextAlone() {
        assertEquals("Groceries", CsvWriter.safe("Groceries"));
        assertEquals("a=b", CsvWriter.safe("a=b"));
        assertEquals("", CsvWriter.safe(null));
        assertEquals("", CsvWriter.safe(""));
    }

    @Test
    void aGuardedFormulaWithACommaIsAlsoQuoted() {
        String text = new String(new CsvWriter().row(CsvWriter.safe("=SUM(1,1)")).toBytes(), StandardCharsets.UTF_8);
        assertTrue(text.contains("\"'=SUM(1,1)\""));
    }
}
