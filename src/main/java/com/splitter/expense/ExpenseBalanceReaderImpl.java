package com.splitter.expense;

import com.splitter.group.ExpenseBalanceReader;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ExpenseBalanceReaderImpl implements ExpenseBalanceReader {

    private final ExpenseRepository expenses;
    private final ExpenseSplitRepository splits;

    public ExpenseBalanceReaderImpl(ExpenseRepository expenses, ExpenseSplitRepository splits) {
        this.expenses = expenses;
        this.splits = splits;
    }

    @Override
    @Transactional(readOnly = true)
    public long netBalancePaise(Long groupId, Long userId) {
        long paid = expenses.sumPaidByUserInGroup(groupId, userId);
        long owed = splits.sumSharesForUserInGroup(groupId, userId);
        // Settlements will be added here in week 3.
        return paid - owed;
    }
}
