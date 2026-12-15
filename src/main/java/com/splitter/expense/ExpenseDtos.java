package com.splitter.expense;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    public record ShareInput(@NotNull Long userId, @NotNull @Positive Long amountPaise) {
    }

    public record PercentageInput(@NotNull Long userId, @NotNull BigDecimal percentage) {
    }

    /**
     * Exactly one of participantUserIds / exactShares / percentageShares must be set, matching splitType.
     * paidBy defaults to the caller when omitted.
     */
    public record CreateExpenseRequest(
            @NotNull @Positive Long amountPaise,
            @NotBlank @Size(max = 255) String description,
            @NotNull SplitType splitType,
            @NotNull LocalDate expenseDate,
            Long paidBy,
            List<Long> participantUserIds,
            @Valid List<ShareInput> exactShares,
            @Valid List<PercentageInput> percentageShares) {
    }

    public record UpdateExpenseRequest(
            @NotNull @Positive Long amountPaise,
            @NotBlank @Size(max = 255) String description,
            @NotNull SplitType splitType,
            @NotNull LocalDate expenseDate,
            List<Long> participantUserIds,
            @Valid List<ShareInput> exactShares,
            @Valid List<PercentageInput> percentageShares) {
    }

    public record SplitView(Long userId, long shareAmountPaise) {
    }

    public record ExpenseView(Long id, Long groupId, Long paidBy, long amountPaise, String description,
                               SplitType splitType, LocalDate expenseDate, Instant createdAt,
                               List<SplitView> splits, boolean hasReceipt) {
    }

    public record ReceiptView(Long id, Long expenseId, String contentType, long sizeBytes, Instant createdAt) {
    }

    public record PageView<T>(List<T> items, int page, int size, long totalElements, int totalPages) {
    }

    public static Map<Long, Long> toExactMap(List<ShareInput> shares) {
        return shares.stream().collect(java.util.stream.Collectors.toMap(
                ShareInput::userId, ShareInput::amountPaise, Long::sum, java.util.LinkedHashMap::new));
    }

    public static Map<Long, BigDecimal> toPercentageMap(List<PercentageInput> shares) {
        return shares.stream().collect(java.util.stream.Collectors.toMap(
                PercentageInput::userId, PercentageInput::percentage, BigDecimal::add, java.util.LinkedHashMap::new));
    }
}
