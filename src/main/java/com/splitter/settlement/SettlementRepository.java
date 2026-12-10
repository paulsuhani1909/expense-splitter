package com.splitter.settlement;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {

    List<Settlement> findByGroupIdOrderByCreatedAtDesc(Long groupId);

    Optional<Settlement> findByGroupIdAndIdempotencyKey(Long groupId, String idempotencyKey);

    /**
     * Locks the row for the duration of the transaction, so two near-simultaneous confirmations of the
     * same settlement cannot both succeed.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Settlement s where s.id = :id")
    Optional<Settlement> findByIdForUpdate(@Param("id") Long id);

    @Query("select coalesce(sum(s.amount), 0) from Settlement s "
            + "where s.groupId = :groupId and s.fromUser = :userId and s.status = 'CONFIRMED'")
    long sumConfirmedPaidByUser(@Param("groupId") Long groupId, @Param("userId") Long userId);

    @Query("select coalesce(sum(s.amount), 0) from Settlement s "
            + "where s.groupId = :groupId and s.toUser = :userId and s.status = 'CONFIRMED'")
    long sumConfirmedReceivedByUser(@Param("groupId") Long groupId, @Param("userId") Long userId);
}
