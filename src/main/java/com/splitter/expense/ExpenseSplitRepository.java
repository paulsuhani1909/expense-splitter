package com.splitter.expense;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, Long> {

    List<ExpenseSplit> findByExpenseId(Long expenseId);

    List<ExpenseSplit> findByExpenseIdIn(Collection<Long> expenseIds);

    void deleteByExpenseId(Long expenseId);

    @Query("select coalesce(sum(s.shareAmount), 0) from ExpenseSplit s "
            + "where s.userId = :userId and s.expenseId in "
            + "(select e.id from Expense e where e.groupId = :groupId)")
    long sumSharesForUserInGroup(@Param("groupId") Long groupId, @Param("userId") Long userId);
}
