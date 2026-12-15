package com.splitter.export;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExportServiceTest {

    @Test
    void slugKeepsOnlySafeCharacters() {
        assertEquals("flat-4b", ExportService.slug("Flat 4B"));
        assertEquals("goa-trip-2026", ExportService.slug("  Goa trip -- 2026!! "));
        assertEquals("group", ExportService.slug("!!!"));
        assertEquals("group", ExportService.slug("सुहानी"));
        // Quotes and line breaks can never reach the download header.
        assertEquals("a-b-c", ExportService.slug("a\"b\r\nc"));
    }
}
