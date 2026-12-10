package com.splitter.settlement;

import com.splitter.settlement.SettlementDtos.BalanceView;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class BalanceController {

    private final SettlementService service;

    public BalanceController(SettlementService service) {
        this.service = service;
    }

    @GetMapping("/groups/{groupId}/balances")
    public List<BalanceView> balances(@AuthenticationPrincipal Long userId, @PathVariable Long groupId) {
        return service.balances(groupId, userId);
    }
}
