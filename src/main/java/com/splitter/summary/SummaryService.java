package com.splitter.summary;

import com.splitter.expense.Expense;
import com.splitter.expense.ExpenseRepository;
import com.splitter.expense.ExpenseSplit;
import com.splitter.expense.ExpenseSplitRepository;
import com.splitter.group.ExpenseAccessSupport;
import com.splitter.summary.SummaryDtos.CategoryTotal;
import com.splitter.summary.SummaryDtos.MemberTotals;
import com.splitter.summary.SummaryDtos.MonthlySummary;
import com.splitter.summary.SummaryDtos.TopExpense;
import com.splitter.user.User;
import com.splitter.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SummaryService {

    private final ExpenseRepository expenses;
    private final ExpenseSplitRepository splits;
    private final UserRepository users;
    private final ExpenseAccessSupport access;

    public SummaryService(ExpenseRepository expenses, ExpenseSplitRepository splits, UserRepository users,
                           ExpenseAccessSupport access) {
        this.expenses = expenses;
        this.splits = splits;
        this.users = users;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public MonthlySummary forMember(Long groupId, Long requesterId, YearMonth month) {
        access.requireMember(groupId, requesterId);
        return compute(groupId, month);
    }

    /** No permission check: callers (the controller above, and the monthly email job) do their own. */
    @Transactional(readOnly = true)
    public MonthlySummary compute(Long groupId, YearMonth month) {
        List<Expense> monthExpenses = expenses.findByGroupIdAndExpenseDateBetween(
                groupId, month.atDay(1), month.atEndOfMonth());
        YearMonth previous = month.minusMonths(1);
        long previousTotal = expenses.sumAmountBetween(groupId, previous.atDay(1), previous.atEndOfMonth());

        List<Long> expenseIds = monthExpenses.stream().map(Expense::getId).toList();
        List<ExpenseSplit> monthSplits = expenseIds.isEmpty() ? List.of() : splits.findByExpenseIdIn(expenseIds);

        // Everyone who is a member now, plus anyone who appears in this month's expenses (e.g. left since).
        Set<Long> userIds = new HashSet<>(access.memberUserIds(groupId));
        monthExpenses.forEach(e -> userIds.add(e.getPaidBy()));
        monthSplits.forEach(s -> userIds.add(s.getUserId()));
        Map<Long, String> names = new HashMap<>();
        for (User u : users.findAllById(userIds)) {
            names.put(u.getId(), u.getName());
        }

        Map<Long, Long> paid = new LinkedHashMap<>();
        Map<Long, Long> share = new LinkedHashMap<>();
        userIds.forEach(id -> {
            paid.put(id, 0L);
            share.put(id, 0L);
        });
        long total = 0;
        for (Expense e : monthExpenses) {
            total += e.getAmount();
            paid.merge(e.getPaidBy(), e.getAmount(), Long::sum);
        }
        for (ExpenseSplit s : monthSplits) {
            share.merge(s.getUserId(), s.getShareAmount(), Long::sum);
        }

        List<MemberTotals> members = userIds.stream()
                .map(id -> new MemberTotals(id, names.getOrDefault(id, "Unknown"), paid.get(id), share.get(id)))
                .sorted(Comparator.comparingLong(MemberTotals::paidPaise).reversed()
                        .thenComparing(MemberTotals::name))
                .toList();

        Map<ExpenseCategory, long[]> byCategory = new EnumMap<>(ExpenseCategory.class);
        for (Expense e : monthExpenses) {
            long[] acc = byCategory.computeIfAbsent(ExpenseCategory.of(e.getDescription()), k -> new long[2]);
            acc[0] += e.getAmount();
            acc[1] += 1;
        }
        List<CategoryTotal> categories = byCategory.entrySet().stream()
                .map(en -> new CategoryTotal(en.getKey().name(), en.getKey().label(), en.getValue()[0],
                        (int) en.getValue()[1]))
                .sorted(Comparator.comparingLong(CategoryTotal::totalPaise).reversed())
                .toList();

        List<TopExpense> top = monthExpenses.stream()
                .sorted(Comparator.comparingLong(Expense::getAmount).reversed())
                .limit(5)
                .map(e -> new TopExpense(e.getId(), e.getDescription(), e.getAmount(), e.getExpenseDate(),
                        names.getOrDefault(e.getPaidBy(), "Unknown")))
                .toList();

        return new MonthlySummary(month.toString(), total, monthExpenses.size(), previousTotal,
                members, categories, top);
    }
}
