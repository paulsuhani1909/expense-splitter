package com.splitter.notify;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/** One row per email sent. Its unique key is what makes "at most once per week / month" true. */
@Entity
@Table(name = "reminder_log")
public class ReminderLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 10)
    private String kind;

    @Column(name = "period_key", nullable = false, length = 10)
    private String periodKey;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    protected ReminderLog() {
    }

    public ReminderLog(Long groupId, Long userId, String kind, String periodKey) {
        this.groupId = groupId;
        this.userId = userId;
        this.kind = kind;
        this.periodKey = periodKey;
    }

    @PrePersist
    void onCreate() {
        this.sentAt = Instant.now();
    }

    public Long getId() { return id; }
}
