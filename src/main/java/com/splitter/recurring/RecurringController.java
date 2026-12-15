package com.splitter.recurring;

import com.splitter.recurring.RecurringDtos.CreateRecurringRequest;
import com.splitter.recurring.RecurringDtos.RecurringView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class RecurringController {

    private final RecurringService service;

    public RecurringController(RecurringService service) {
        this.service = service;
    }

    @PostMapping("/groups/{groupId}/recurring")
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringView create(@AuthenticationPrincipal Long userId, @PathVariable Long groupId,
                                 @Valid @RequestBody CreateRecurringRequest req) {
        return service.create(groupId, userId, req);
    }

    @GetMapping("/groups/{groupId}/recurring")
    public List<RecurringView> list(@AuthenticationPrincipal Long userId, @PathVariable Long groupId) {
        return service.list(groupId, userId);
    }

    @DeleteMapping("/recurring/{ruleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long ruleId) {
        service.delete(ruleId, userId);
    }
}
