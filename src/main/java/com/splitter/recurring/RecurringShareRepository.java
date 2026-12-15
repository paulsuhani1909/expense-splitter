package com.splitter.recurring;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecurringShareRepository extends JpaRepository<RecurringShare, Long> {

    List<RecurringShare> findByRecurringId(Long recurringId);
}
