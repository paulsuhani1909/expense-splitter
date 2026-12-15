package com.splitter.summary;

import com.splitter.common.BadRequestException;
import com.splitter.summary.SummaryDtos.MonthlySummary;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

@RestController
@RequestMapping("/api/v1")
public class SummaryController {

    private final SummaryService service;
    private final Clock clock;

    public SummaryController(SummaryService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    /** month is optional and looks like 2026-11; it defaults to the current month. */
    @GetMapping("/groups/{groupId}/summary")
    public MonthlySummary summary(@AuthenticationPrincipal Long userId, @PathVariable Long groupId,
                                   @RequestParam(required = false) String month) {
        YearMonth ym;
        try {
            ym = month == null || month.isBlank() ? YearMonth.now(clock) : YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new BadRequestException("month must look like 2026-11");
        }
        return service.forMember(groupId, userId, ym);
    }
}
