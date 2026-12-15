package com.splitter.recurring;

import com.splitter.common.ApiException;
import com.splitter.common.BadRequestException;
import com.splitter.common.NotFoundException;
import com.splitter.expense.ExpenseDtos.SplitView;
import com.splitter.expense.ExpenseService;
import com.splitter.group.ExpenseAccessSupport;
import com.splitter.recurring.RecurringDtos.CreateRecurringRequest;
import com.splitter.recurring.RecurringDtos.RecurringView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Repeating bills such as rent and wifi.
 *
 * A rule stores the exact split it was created with. Each time one comes due, the rule turns into an
 * ordinary expense (so balances, exports and summaries treat it like any other) using an idempotency key of
 * "rec-{rule}-{occurrence}", which is why running the daily job twice can never double-charge anyone.
 */
@Service
public class RecurringService {

    private static final Logger log = LoggerFactory.getLogger(RecurringService.class);

    /** A rule that is far behind catches up this many occurrences per run, so one bad rule cannot hog a run. */
    static final int MAX_CATCH_UP = 12;

    private final RecurringExpenseRepository rules;
    private final RecurringShareRepository shares;
    private final ExpenseService expenseService;
    private final ExpenseAccessSupport access;
    private final Clock clock;

    public RecurringService(RecurringExpenseRepository rules, RecurringShareRepository shares,
                             ExpenseService expenseService, ExpenseAccessSupport access, Clock clock) {
        this.rules = rules;
        this.shares = shares;
        this.expenseService = expenseService;
        this.access = access;
        this.clock = clock;
    }

    @Transactional
    public RecurringView create(Long groupId, Long requesterId, CreateRecurringRequest req) {
        access.requireMember(groupId, requesterId);
        LocalDate today = LocalDate.now(clock);
        if (req.startDate().isBefore(today.minusYears(1))) {
            throw new BadRequestException("The start date can't be more than a year ago");
        }
        Long paidBy = req.paidBy() != null ? req.paidBy() : requesterId;
        access.requireMember(groupId, paidBy);

        Map<Long, Long> computed = expenseService.computeShares(req.amountPaise(), req.splitType(),
                req.participantUserIds(), req.exactShares(), req.percentageShares());
        computed.keySet().forEach(userId -> access.requireMember(groupId, userId));

        RecurringExpense rule = rules.save(new RecurringExpense(groupId, requesterId, paidBy, req.amountPaise(),
                req.description().trim(), req.splitType(), req.frequency(), req.startDate()));
        computed.forEach((userId, amount) -> shares.save(new RecurringShare(rule.getId(), userId, amount)));

        // If it is already due (starts today or earlier), the first expense appears straight away
        // instead of waiting for tomorrow's job.
        generateDueFor(rule.getId(), today);
        return toView(rule);
    }

    @Transactional(readOnly = true)
    public List<RecurringView> list(Long groupId, Long requesterId) {
        access.requireMember(groupId, requesterId);
        return rules.findByGroupIdOrderByIdAsc(groupId).stream().map(this::toView).toList();
    }

    /** Stopping a repeating bill keeps every expense it has already created. */
    @Transactional
    public void delete(Long ruleId, Long requesterId) {
        RecurringExpense rule = rules.findById(ruleId)
                .orElseThrow(() -> new NotFoundException("Repeating expense not found"));
        access.requireEditor(rule.getGroupId(), requesterId, rule.getCreatedBy());
        rules.delete(rule);
    }

    @Transactional(readOnly = true)
    public List<Long> dueRuleIds(LocalDate today) {
        return rules.findDueIds(today);
    }

    /**
     * Creates every occurrence of one rule that is due on or before {@code today}. The daily job calls this
     * once per rule so each rule commits on its own: one broken rule never blocks the others.
     */
    @Transactional
    public int generateDueFor(Long ruleId, LocalDate today) {
        RecurringExpense rule = rules.findById(ruleId).orElse(null);
        if (rule == null || !rule.isActive()) {
            return 0;
        }
        Map<Long, Long> shareMap = new LinkedHashMap<>();
        shares.findByRecurringId(ruleId).forEach(s -> shareMap.put(s.getUserId(), s.getShareAmount()));

        // If someone has left the group since the rule was made, stop the rule rather than charging
        // a non-member. (Checked here, before any write, so nothing is half-created.)
        try {
            access.requireMember(rule.getGroupId(), rule.getPaidBy());
            shareMap.keySet().forEach(userId -> access.requireMember(rule.getGroupId(), userId));
        } catch (ApiException e) {
            log.warn("Pausing repeating expense {}: {}", ruleId, e.getMessage());
            rule.setActive(false);
            return 0;
        }

        int created = 0;
        while (created < MAX_CATCH_UP && !rule.getNextDueDate().isAfter(today)) {
            String key = "rec-" + rule.getId() + "-" + rule.getOccurrences();
            expenseService.createFromRecurring(rule.getGroupId(), rule.getPaidBy(), rule.getAmount(),
                    rule.getDescription(), rule.getSplitType(), rule.getNextDueDate(), shareMap, key);
            rule.advance();
            created++;
        }
        return created;
    }

    private RecurringView toView(RecurringExpense r) {
        List<SplitView> shareViews = shares.findByRecurringId(r.getId()).stream()
                .map(s -> new SplitView(s.getUserId(), s.getShareAmount()))
                .toList();
        return new RecurringView(r.getId(), r.getGroupId(), r.getPaidBy(), r.getAmount(), r.getDescription(),
                r.getSplitType(), r.getFrequency(), r.getNextDueDate(), r.isActive(), shareViews);
    }
}
