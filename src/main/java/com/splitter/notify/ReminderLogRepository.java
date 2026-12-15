package com.splitter.notify;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReminderLogRepository extends JpaRepository<ReminderLog, Long> {

    boolean existsByGroupIdAndUserIdAndKindAndPeriodKey(Long groupId, Long userId, String kind, String periodKey);
}
