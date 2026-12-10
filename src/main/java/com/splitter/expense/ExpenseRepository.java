package com.splitter.expense;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    Page<Expense> findByGroupIdOrderByExpenseDateDescIdDesc(Long groupId, Pageable pageable);

    Optional<Expense> findByGroupIdAndIdempotencyKey(Long groupId, String idempotencyKey);

    @Query("select coalesce(sum(e.amount), 0) from Expense e where e.groupId = :groupId and e.paidBy = :userId")
    long sumPaidByUserInGroup(@Param("groupId") Long groupId, @Param("userId") Long userId);
}
