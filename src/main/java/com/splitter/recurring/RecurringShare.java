package com.splitter.recurring;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "recurring_expense_shares")
public class RecurringShare {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recurring_id", nullable = false)
    private Long recurringId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "share_amount", nullable = false)
    private long shareAmount;

    protected RecurringShare() {
    }

    public RecurringShare(Long recurringId, Long userId, long shareAmount) {
        this.recurringId = recurringId;
        this.userId = userId;
        this.shareAmount = shareAmount;
    }

    public Long getUserId() { return userId; }
    public long getShareAmount() { return shareAmount; }
}
