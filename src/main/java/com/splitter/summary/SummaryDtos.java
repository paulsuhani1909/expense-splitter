package com.splitter.summary;

import java.time.LocalDate;
import java.util.List;

public final class SummaryDtos {

    private SummaryDtos() {
    }

    public record MemberTotals(Long userId, String name, long paidPaise, long sharePaise) {
    }

    public record CategoryTotal(String category, String label, long totalPaise, int count) {
    }

    public record TopExpense(Long id, String description, long amountPaise, LocalDate date, String paidByName) {
    }

    /** previousMonthTotalPaise lets the screen say "up 12% on last month". */
    public record MonthlySummary(String month, long totalPaise, int expenseCount, long previousMonthTotalPaise,
                                  List<MemberTotals> members, List<CategoryTotal> categories,
                                  List<TopExpense> topExpenses) {
    }
}
