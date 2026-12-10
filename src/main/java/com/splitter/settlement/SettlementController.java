package com.splitter.settlement;

import com.splitter.settlement.SettlementDtos.CreateSettlementRequest;
import com.splitter.settlement.SettlementDtos.SettlementView;
import com.splitter.settlement.SettlementDtos.SimplifyResult;
import com.splitter.settlement.SettlementDtos.UpiLinkView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class SettlementController {

    private final SettlementService service;

    public SettlementController(SettlementService service) {
        this.service = service;
    }

    @PostMapping("/groups/{groupId}/settlements")
    @ResponseStatus(HttpStatus.CREATED)
    public SettlementView create(@AuthenticationPrincipal Long userId, @PathVariable Long groupId,
                                  @Valid @RequestBody CreateSettlementRequest req,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return service.create(groupId, userId, req, idempotencyKey);
    }

    @GetMapping("/groups/{groupId}/settlements")
    public List<SettlementView> list(@AuthenticationPrincipal Long userId, @PathVariable Long groupId) {
        return service.list(groupId, userId);
    }

    @PostMapping("/settlements/{settlementId}/confirm")
    public SettlementView confirm(@AuthenticationPrincipal Long userId, @PathVariable Long settlementId) {
        return service.confirm(settlementId, userId);
    }

    @GetMapping("/settlements/{settlementId}/upi-link")
    public UpiLinkView upiLink(@AuthenticationPrincipal Long userId, @PathVariable Long settlementId) {
        return service.upiLink(settlementId, userId);
    }

    @GetMapping("/groups/{groupId}/simplify")
    public SimplifyResult simplify(@AuthenticationPrincipal Long userId, @PathVariable Long groupId) {
        return service.simplify(groupId, userId);
    }
}
