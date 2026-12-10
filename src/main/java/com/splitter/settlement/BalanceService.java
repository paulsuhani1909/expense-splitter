package com.splitter.settlement;

import com.splitter.expense.ExpenseRepository;
import com.splitter.expense.ExpenseSplitRepository;
import com.splitter.group.ExpenseAccessSupport;
import com.splitter.group.ExpenseBalanceReader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The one place that answers "where does this group's money stand" -- folding expenses (who paid, who
 * owes a share) together with confirmed settlements (who has already paid whom back outside the ledger).
 * Implements the group package's ExpenseBalanceReader so GroupService can block removing a member who
 * still has an open balance, without depending on this package's concrete classes.
 */
@Service
public class BalanceService implements ExpenseBalanceReader {

    private final ExpenseRepository expenses;
    private final ExpenseSplitRepository splits;
    private final SettlementRepository settlements;
    private final ExpenseAccessSupport access;

    public BalanceService(ExpenseRepository expenses, ExpenseSplitRepository splits,
                           SettlementRepository settlements, ExpenseAccessSupport access) {
        this.expenses = expenses;
        this.splits = splits;
        this.settlements = settlements;
        this.access = access;
    }

    /** Positive = the group owes them money. Negative = they owe the group money. */
    @Override
    @Transactional(readOnly = true)
    public long netBalancePaise(Long groupId, Long userId) {
        long paid = expenses.sumPaidByUserInGroup(groupId, userId);
        long owed = splits.sumSharesForUserInGroup(groupId, userId);
        long settledPaidByUser = settlements.sumConfirmedPaidByUser(groupId, userId);
        long settledReceivedByUser = settlements.sumConfirmedReceivedByUser(groupId, userId);
        return paid - owed + settledPaidByUser - settledReceivedByUser;
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> netBalances(Long groupId) {
        return access.memberUserIds(groupId).stream()
                .collect(Collectors.toMap(Function.identity(), userId -> netBalancePaise(groupId, userId),
                        (a, b) -> a, LinkedHashMap::new));
    }
}
