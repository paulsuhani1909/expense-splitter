package com.splitter.settlement;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.util.List;

public final class SettlementDtos {

    private SettlementDtos() {
    }

    public record CreateSettlementRequest(@NotNull Long toUserId, @NotNull @Positive Long amountPaise) {
    }

    public record SettlementView(Long id, Long groupId, Long fromUserId, Long toUserId, long amountPaise,
                                  Settlement.Status status, Instant createdAt, Instant settledAt) {
    }

    public record SimplifiedPaymentView(Long fromUserId, String fromName, Long toUserId, String toName,
                                         long amountPaise) {
    }

    public record SimplifyResult(List<SimplifiedPaymentView> payments) {
    }

    public record BalanceView(Long userId, String name, long netBalancePaise) {
    }

    public record UpiLinkView(String url) {
    }
}
