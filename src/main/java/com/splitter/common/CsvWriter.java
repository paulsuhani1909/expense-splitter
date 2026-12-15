package com.splitter.common;

import java.nio.charset.StandardCharsets;

/**
 * Builds CSV text that opens correctly in Excel and Google Sheets.
 *
 * - A UTF-8 byte order mark at the start, so Excel reads names like "Åsa" or "सुहानी" properly.
 * - Cells containing commas, quotes or line breaks are quoted (RFC 4180).
 * - {@link #safe(String)} defuses "CSV injection": a description such as =HYPERLINK(...) would otherwise run
 *   as a formula when someone opens the export in a spreadsheet. Anything a user typed goes through it.
 */
public final class CsvWriter {

    private final StringBuilder out = new StringBuilder("﻿");

    public CsvWriter row(String... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(quote(cells[i]));
        }
        out.append("\r\n");
        return this;
    }

    public byte[] toBytes() {
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Neutralises spreadsheet formulas in user-typed text by prefixing an apostrophe. */
    public static String safe(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }

    static String quote(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
