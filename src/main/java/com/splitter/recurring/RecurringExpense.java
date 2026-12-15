package com.splitter.recurring;

import com.splitter.expense.SplitType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "recurring_expenses")
public class RecurringExpense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "paid_by", nullable = false)
    private Long paidBy;

    /** Paise. */
    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(name = "split_type", nullable = false, length = 12)
    private String splitType;

    @Column(nullable = false, length = 10)
    private String frequency;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private int occurrences;

    @Column(name = "next_due_date", nullable = false)
    private LocalDate nextDueDate;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RecurringExpense() {
    }

    public RecurringExpense(Long groupId, Long createdBy, Long paidBy, long amount, String description,
                            SplitType splitType, Frequency frequency, LocalDate startDate) {
        this.groupId = groupId;
        this.createdBy = createdBy;
        this.paidBy = paidBy;
        this.amount = amount;
        this.description = description;
        this.splitType = splitType.name();
        this.frequency = frequency.name();
        this.startDate = startDate;
        this.occurrences = 0;
        this.nextDueDate = startDate;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    /** Called after an occurrence has been turned into a real expense. */
    public void advance() {
        this.occurrences++;
        this.nextDueDate = getFrequency().dateOf(startDate, occurrences);
    }

    public Long getId() { return id; }
    public Long getGroupId() { return groupId; }
    public Long getCreatedBy() { return createdBy; }
    public Long getPaidBy() { return paidBy; }
    public long getAmount() { return amount; }
    public String getDescription() { return description; }
    public SplitType getSplitType() { return SplitType.valueOf(splitType); }
    public Frequency getFrequency() { return Frequency.valueOf(frequency); }
    public LocalDate getStartDate() { return startDate; }
    public int getOccurrences() { return occurrences; }
    public LocalDate getNextDueDate() { return nextDueDate; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
