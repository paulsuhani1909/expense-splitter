package com.splitter.expense;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ReceiptTypeDetectionTest {

    @Test
    void recognisesAllowedTypesFromTheirFirstBytes() {
        assertEquals("image/jpeg", ReceiptService.detectContentType(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}));
        assertEquals("image/png", ReceiptService.detectContentType(
                new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0}));
        assertEquals("image/webp", ReceiptService.detectContentType(
                new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'}));
        assertEquals("application/pdf", ReceiptService.detectContentType("%PDF-1.7 ...".getBytes()));
    }

    @Test
    void rejectsEverythingElse() {
        assertNull(ReceiptService.detectContentType("hello world".getBytes()));
        assertNull(ReceiptService.detectContentType("<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".getBytes()));
        assertNull(ReceiptService.detectContentType("<html><script>alert(1)</script></html>".getBytes()));
        assertNull(ReceiptService.detectContentType(new byte[0]));
        // A RIFF file that is not WebP (for example a WAV audio file).
        assertNull(ReceiptService.detectContentType(new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'}));
    }

    @Test
    void picksFileExtensionsForDownloads() {
        assertEquals("jpg", ReceiptService.extensionFor("image/jpeg"));
        assertEquals("png", ReceiptService.extensionFor("image/png"));
        assertEquals("webp", ReceiptService.extensionFor("image/webp"));
        assertEquals("pdf", ReceiptService.extensionFor("application/pdf"));
    }
}
