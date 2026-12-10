package com.splitter.settlement;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DebtSimplifierTest {

    @Test
    void groupAlreadyAtZeroNeedsNoPayments() {
        Map<Long, Long> balances = Map.of(1L, 0L, 2L, 0L, 3L, 0L);
        assertThat(DebtSimplifier.simplify(balances)).isEmpty();
    }

    @Test
    void emptyGroupNeedsNoPayments() {
        assertThat(DebtSimplifier.simplify(Map.of())).isEmpty();
    }

    @Test
    void threePersonChainCollapsesToOnePayment() {
        // A owes B 100, B owes C 100 -> nets to A:-100, B:0 (drops out), C:+100.
        // The simplifier should skip B entirely and have A pay C directly.
        Map<Long, Long> balances = Map.of(1L, -100L, 2L, 0L, 3L, 100L);
        List<SimplifiedPayment> payments = DebtSimplifier.simplify(balances);

        assertThat(payments).hasSize(1);
        assertThat(payments.get(0).fromUserId()).isEqualTo(1L);
        assertThat(payments.get(0).toUserId()).isEqualTo(3L);
        assertThat(payments.get(0).amountPaise()).isEqualTo(100L);
    }

    @Test
    void matchesLargestCreditorAgainstLargestDebtorFirst() {
        // A:+50, B:+30, C:-80 -> the single debtor C must cover both creditors.
        Map<Long, Long> balances = new HashMap<>();
        balances.put(1L, 50L);
        balances.put(2L, 30L);
        balances.put(3L, -80L);

        List<SimplifiedPayment> payments = DebtSimplifier.simplify(balances);

        assertThat(payments).hasSize(2);
        long totalFromC = payments.stream().filter(p -> p.fromUserId().equals(3L)).mapToLong(SimplifiedPayment::amountPaise).sum();
        assertThat(totalFromC).isEqualTo(80L);
        assertSettlesEveryoneToZero(balances, payments);
    }

    @Test
    void neverProducesMoreThanNMinusOnePayments() {
        Map<Long, Long> balances = new HashMap<>();
        balances.put(1L, 1200L);
        balances.put(2L, -300L);
        balances.put(3L, -400L);
        balances.put(4L, 700L);
        balances.put(5L, -1200L);

        List<SimplifiedPayment> payments = DebtSimplifier.simplify(balances);

        assertThat(payments.size()).isLessThanOrEqualTo(balances.size() - 1);
        assertSettlesEveryoneToZero(balances, payments);
    }

    @Test
    void oddPaiseFromUnevenSplitsStillSettlesExactly() {
        // Simulates a 1000-paise expense split three ways (334/333/333) where the payer also owes a share.
        Map<Long, Long> balances = Map.of(1L, 667L, 2L, -333L, 3L, -334L);
        List<SimplifiedPayment> payments = DebtSimplifier.simplify(balances);
        assertSettlesEveryoneToZero(balances, payments);
    }

    /** Applies every payment to a working copy of the balances and asserts everyone lands on exactly zero. */
    private static void assertSettlesEveryoneToZero(Map<Long, Long> original, List<SimplifiedPayment> payments) {
        Map<Long, Long> working = new HashMap<>(original);
        for (SimplifiedPayment p : payments) {
            working.merge(p.fromUserId(), p.amountPaise(), Long::sum);
            working.merge(p.toUserId(), -p.amountPaise(), Long::sum);
        }
        working.forEach((userId, balance) -> assertThat(balance).as("balance for user " + userId).isZero());
    }
}
