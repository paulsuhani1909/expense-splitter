package com.splitter.recurring;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface RecurringExpenseRepository extends JpaRepository<RecurringExpense, Long> {

    List<RecurringExpense> findByGroupIdOrderByIdAsc(Long groupId);

    @Query("select r.id from RecurringExpense r where r.active = true and r.nextDueDate <= :today order by r.id")
    List<Long> findDueIds(@Param("today") LocalDate today);
}
