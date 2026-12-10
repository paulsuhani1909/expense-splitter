package com.splitter.expense;

import com.splitter.common.BadRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SplitCalculatorTest {

    @Test
    void equalSplitDividesEvenlyWhenItDivides() {
        Map<Long, Long> shares = SplitCalculator.equal(300, List.of(1L, 2L, 3L));
        assertThat(shares).containsExactlyInAnyOrderEntriesOf(Map.of(1L, 100L, 2L, 100L, 3L, 100L));
        assertThat(shares.values().stream().mapToLong(Long::longValue).sum()).isEqualTo(300);
    }

    @Test
    void equalSplitGivesLeftoverPaiseToFirstParticipants() {
        // 1000 paise across 3 people: 333, 333, 334 -- the extra paisa goes to someone, never vanishes.
        Map<Long, Long> shares = SplitCalculator.equal(1000, List.of(1L, 2L, 3L));
        assertThat(shares.values().stream().mapToLong(Long::longValue).sum()).isEqualTo(1000);
        assertThat(shares.get(1L)).isEqualTo(334L); // first participant absorbs the extra paisa
        assertThat(shares.get(2L)).isEqualTo(333L);
        assertThat(shares.get(3L)).isEqualTo(333L);
    }

    @Test
    void equalSplitWithOneRupeeAcrossSevenPeopleNeverLosesAPaisa() {
        Map<Long, Long> shares = SplitCalculator.equal(100, List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L));
        assertThat(shares.values().stream().mapToLong(Long::longValue).sum()).isEqualTo(100);
    }

    @Test
    void equalSplitRejectsZeroOrNegativeAmount() {
        assertThatThrownBy(() -> SplitCalculator.equal(0, List.of(1L, 2L)))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> SplitCalculator.equal(-500, List.of(1L, 2L)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void equalSplitRejectsEmptyParticipants() {
        assertThatThrownBy(() -> SplitCalculator.equal(100, List.of()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void exactSplitAcceptsSharesThatSumToTheAmount() {
        Map<Long, Long> shares = SplitCalculator.exact(500, Map.of(1L, 200L, 2L, 300L));
        assertThat(shares).containsExactlyInAnyOrderEntriesOf(Map.of(1L, 200L, 2L, 300L));
    }

    @Test
    void exactSplitRejectsSharesThatDoNotSumToTheAmount() {
        assertThatThrownBy(() -> SplitCalculator.exact(500, Map.of(1L, 200L, 2L, 250L)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("450");
    }

    @Test
    void exactSplitRejectsNegativeShare() {
        assertThatThrownBy(() -> SplitCalculator.exact(500, Map.of(1L, -100L, 2L, 600L)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void percentageSplitThatDividesEvenlyGivesExactShares() {
        Map<Long, Long> shares = SplitCalculator.percentage(1000,
                Map.of(1L, new BigDecimal("50"), 2L, new BigDecimal("50")));
        assertThat(shares).containsExactlyInAnyOrderEntriesOf(Map.of(1L, 500L, 2L, 500L));
    }

    @Test
    void percentageSplitWithThreeWayThirdsNeverLosesAPaisa() {
        // 100 paise at 33.33 / 33.33 / 33.34 percent -- rounding must still land on exactly 100.
        Map<Long, Long> shares = SplitCalculator.percentage(100, Map.of(
                1L, new BigDecimal("33.33"), 2L, new BigDecimal("33.33"), 3L, new BigDecimal("33.34")));
        assertThat(shares.values().stream().mapToLong(Long::longValue).sum()).isEqualTo(100);
    }

    @Test
    void percentageSplitRejectsPercentagesNotSummingTo100() {
        assertThatThrownBy(() -> SplitCalculator.percentage(1000,
                Map.of(1L, new BigDecimal("40"), 2L, new BigDecimal("40"))))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void percentageSplitAllowsSmallRoundingToleranceInInputPercentages() {
        // 33.33 + 33.33 + 33.34 = 100.00 exactly, but real-world input like 33.333*3 = 99.999 should
        // still be accepted within the 0.01 tolerance.
        Map<Long, Long> shares = SplitCalculator.percentage(9999, Map.of(
                1L, new BigDecimal("33.333"), 2L, new BigDecimal("33.333"), 3L, new BigDecimal("33.333")));
        assertThat(shares.values().stream().mapToLong(Long::longValue).sum()).isEqualTo(9999);
    }
}
