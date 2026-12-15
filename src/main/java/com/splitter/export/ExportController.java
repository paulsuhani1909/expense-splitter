package com.splitter.export;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/groups/{groupId}/export")
public class ExportController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ExportService service;

    public ExportController(ExportService service) {
        this.service = service;
    }

    @GetMapping("/expenses.csv")
    public ResponseEntity<byte[]> expenses(@AuthenticationPrincipal Long userId, @PathVariable Long groupId) {
        return asDownload(service.expensesCsv(groupId, userId));
    }

    @GetMapping("/settlements.csv")
    public ResponseEntity<byte[]> settlements(@AuthenticationPrincipal Long userId, @PathVariable Long groupId) {
        return asDownload(service.settlementsCsv(groupId, userId));
    }

    private static ResponseEntity<byte[]> asDownload(ExportService.CsvFile file) {
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.filename() + "\"")
                .body(file.bytes());
    }
}
