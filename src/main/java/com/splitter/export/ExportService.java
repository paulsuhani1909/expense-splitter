package com.splitter.export;

import com.splitter.common.CsvWriter;
import com.splitter.common.Money;
import com.splitter.expense.Expense;
import com.splitter.expense.ExpenseRepository;
import com.splitter.expense.ExpenseSplit;
import com.splitter.expense.ExpenseSplitRepository;
import com.splitter.group.ExpenseAccessSupport;
import com.splitter.group.ExpenseGroup;
import com.splitter.group.ExpenseGroupRepository;
import com.splitter.settlement.Settlement;
import com.splitter.settlement.SettlementRepository;
import com.splitter.user.User;
import com.splitter.user.UserRepository;
import com.splitter.common.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ExportService {

    public record CsvFile(String filename, byte[] bytes) {
    }

    private final ExpenseRepository expenses;
    private final ExpenseSplitRepository splits;
    private final SettlementRepository settlements;
    private final ExpenseGroupRepository groups;
    private final UserRepository users;
    private final ExpenseAccessSupport access;

    public ExportService(ExpenseRepository expenses, ExpenseSplitRepository splits,
                          SettlementRepository settlements, ExpenseGroupRepository groups, UserRepository users,
                          ExpenseAccessSupport access) {
        this.expenses = expenses;
        this.splits = splits;
        this.settlements = settlements;
        this.groups = groups;
        this.users = users;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public CsvFile expensesCsv(Long groupId, Long requesterId) {
        access.requireMember(groupId, requesterId);
        ExpenseGroup group = loadGroup(groupId);
        List<Expense> all = expenses.findByGroupIdOrderByExpenseDateAscIdAsc(groupId);
        List<Long> ids = all.stream().map(Expense::getId).toList();
        List<ExpenseSplit> allSplits = ids.isEmpty() ? List.of() : splits.findByExpenseIdIn(ids);

        Set<Long> userIds = new HashSet<>();
        all.forEach(e -> userIds.add(e.getPaidBy()));
        allSplits.forEach(s -> userIds.add(s.getUserId()));
        Map<Long, String> names = names(userIds);

        Map<Long, List<ExpenseSplit>> splitsByExpense = allSplits.stream()
                .collect(Collectors.groupingBy(ExpenseSplit::getExpenseId));

        CsvWriter csv = new CsvWriter().row("Date", "Description", "Paid by", "Amount (INR)", "Split type", "Shares");
        for (Expense e : all) {
            List<String> parts = new ArrayList<>();
            for (ExpenseSplit s : splitsByExpense.getOrDefault(e.getId(), List.of())) {
                parts.add(names.getOrDefault(s.getUserId(), "Unknown") + " " + Money.format(s.getShareAmount()));
            }
            csv.row(e.getExpenseDate().toString(),
                    CsvWriter.safe(e.getDescription()),
                    CsvWriter.safe(names.getOrDefault(e.getPaidBy(), "Unknown")),
                    Money.format(e.getAmount()),
                    e.getSplitType().name(),
                    CsvWriter.safe(String.join("; ", parts)));
        }
        return new CsvFile(slug(group.getName()) + "-expenses.csv", csv.toBytes());
    }

    @Transactional(readOnly = true)
    public CsvFile settlementsCsv(Long groupId, Long requesterId) {
        access.requireMember(groupId, requesterId);
        ExpenseGroup group = loadGroup(groupId);
        List<Settlement> all = settlements.findByGroupIdOrderByCreatedAtDesc(groupId);

        Set<Long> userIds = new HashSet<>();
        all.forEach(s -> {
            userIds.add(s.getFromUser());
            userIds.add(s.getToUser());
        });
        Map<Long, String> names = names(userIds);

        CsvWriter csv = new CsvWriter().row("Recorded at", "Status", "From", "To", "Amount (INR)", "Confirmed at");
        for (Settlement s : all) {
            csv.row(s.getCreatedAt().toString(),
                    s.getStatus().name(),
                    CsvWriter.safe(names.getOrDefault(s.getFromUser(), "Unknown")),
                    CsvWriter.safe(names.getOrDefault(s.getToUser(), "Unknown")),
                    Money.format(s.getAmount()),
                    s.getSettledAt() == null ? "" : s.getSettledAt().toString());
        }
        return new CsvFile(slug(group.getName()) + "-settlements.csv", csv.toBytes());
    }

    private Map<Long, String> names(Set<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        for (User u : users.findAllById(userIds)) {
            names.put(u.getId(), u.getName());
        }
        return names;
    }

    private ExpenseGroup loadGroup(Long groupId) {
        return groups.findById(groupId).orElseThrow(() -> new NotFoundException("Group not found"));
    }

    /** Lower-case letters, digits and single dashes only, so the name is always safe in a download header. */
    static String slug(String name) {
        String slug = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return slug.isEmpty() ? "group" : slug;
    }
}
