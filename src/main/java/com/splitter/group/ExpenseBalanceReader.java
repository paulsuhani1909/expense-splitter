package com.splitter.group;

/**
 * Lets the group package ask "is this member settled up" without depending on the expense package's
 * internals. Implemented in com.splitter.expense once expenses and settlements exist.
 */
public interface ExpenseBalanceReader {
    /** Net balance in paise: positive means the group owes them, negative means they owe the group. */
    long netBalancePaise(Long groupId, Long userId);
}
