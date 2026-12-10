package com.splitter.expense;

import com.splitter.common.BadRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns one expense amount into per-user shares that always sum EXACTLY to the amount, in paise.
 * Pure and stateless on purpose, so it is easy to unit test on its own.
 */
public final class SplitCalculator {

    private SplitCalculator() {
    }

    /** Equal split across participants. Order matters: any leftover paise go to the first participants. */
    public static Map<Long, Long> equal(long amountPaise, List<Long> participantUserIds) {
        requireAmount(amountPaise);
        if (participantUserIds == null || participantUserIds.isEmpty()) {
            throw new BadRequestException("An expense needs at least one participant");
        }
        int n = participantUserIds.size();
        long base = amountPaise / n;
        long remainder = amountPaise % n;

        Map<Long, Long> shares = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            long share = base + (i < remainder ? 1 : 0);
            shares.merge(participantUserIds.get(i), share, Long::sum);
        }
        return shares;
    }

    /** Exact amounts per user; they must sum to the expense amount exactly. */
    public static Map<Long, Long> exact(long amountPaise, Map<Long, Long> exactShares) {
        requireAmount(amountPaise);
        if (exactShares == null || exactShares.isEmpty()) {
            throw new BadRequestException("Exact splits need at least one share");
        }
        long sum = 0;
        for (long share : exactShares.values()) {
            if (share < 0) {
                throw new BadRequestException("A share cannot be negative");
            }
            sum += share;
        }
        if (sum != amountPaise) {
            throw new BadRequestException(
                    "Exact shares must sum to the expense amount (got " + sum + ", expected " + amountPaise + ")");
        }
        return new LinkedHashMap<>(exactShares);
    }

    /**
     * Percentage split. Percentages must sum to exactly 100 (within 0.01 tolerance). Rounds each share down
     * to whole paise, then hands the leftover paise to the users with the largest fractional remainder first
     * (the "largest remainder method"), so the shares always sum exactly to the amount.
     */
    public static Map<Long, Long> percentage(long amountPaise, Map<Long, BigDecimal> percentages) {
        requireAmount(amountPaise);
        if (percentages == null || percentages.isEmpty()) {
            throw new BadRequestException("Percentage splits need at least one share");
        }
        BigDecimal total = percentages.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.subtract(BigDecimal.valueOf(100)).abs().compareTo(new BigDecimal("0.01")) > 0) {
            throw new BadRequestException("Percentages must sum to 100 (got " + total + ")");
        }

        record Entry(Long userId, long base, BigDecimal remainder) {
        }

        BigDecimal amount = BigDecimal.valueOf(amountPaise);
        List<Entry> entries = percentages.entrySet().stream()
                .map(e -> {
                    BigDecimal exact = amount.multiply(e.getValue()).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
                    BigDecimal base = exact.setScale(0, RoundingMode.DOWN);
                    return new Entry(e.getKey(), base.longValueExact(), exact.subtract(base));
                })
                .sorted((a, b) -> b.remainder().compareTo(a.remainder()))
                .toList();

        long distributed = entries.stream().mapToLong(Entry::base).sum();
        long leftover = amountPaise - distributed;

        Map<Long, Long> shares = new LinkedHashMap<>();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            long share = e.base() + (i < leftover ? 1 : 0);
            shares.merge(e.userId(), share, Long::sum);
        }
        return shares;
    }

    private static void requireAmount(long amountPaise) {
        if (amountPaise <= 0) {
            throw new BadRequestException("Expense amount must be greater than zero");
        }
    }
}
