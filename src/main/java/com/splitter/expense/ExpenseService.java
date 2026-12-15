package com.splitter.expense;

import com.splitter.common.BadRequestException;
import com.splitter.common.NotFoundException;
import com.splitter.expense.ExpenseDtos.CreateExpenseRequest;
import com.splitter.expense.ExpenseDtos.ExpenseView;
import com.splitter.expense.ExpenseDtos.PageView;
import com.splitter.expense.ExpenseDtos.SplitView;
import com.splitter.expense.ExpenseDtos.UpdateExpenseRequest;
import com.splitter.group.ExpenseAccessSupport;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class ExpenseService {

    private final ExpenseRepository expenses;
    private final ExpenseSplitRepository splits;
    private final ExpenseAccessSupport access;
    private final ReceiptRepository receipts;

    public ExpenseService(ExpenseRepository expenses, ExpenseSplitRepository splits,
                           ExpenseAccessSupport access, ReceiptRepository receipts) {
        this.expenses = expenses;
        this.splits = splits;
        this.access = access;
        this.receipts = receipts;
    }

    @Transactional
    public ExpenseView create(Long groupId, Long requesterId, CreateExpenseRequest req, String idempotencyKey) {
        access.requireMember(groupId, requesterId);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = expenses.findByGroupIdAndIdempotencyKey(groupId, idempotencyKey);
            if (existing.isPresent()) {
                return toView(existing.get());
            }
        }

        Long paidBy = req.paidBy() != null ? req.paidBy() : requesterId;
        access.requireMember(groupId, paidBy);

        Map<Long, Long> shares = computeShares(req.amountPaise(), req.splitType(),
                req.participantUserIds(), req.exactShares(), req.percentageShares());
        shares.keySet().forEach(userId -> access.requireMember(groupId, userId));

        Expense expense = new Expense(groupId, paidBy, req.amountPaise(), req.description().trim(),
                req.splitType(), req.expenseDate(), idempotencyKey);
        try {
            expense = expenses.save(expense);
        } catch (DataIntegrityViolationException e) {
            // Two requests with the same idempotency key raced each other; the other one wins.
            return expenses.findByGroupIdAndIdempotencyKey(groupId, idempotencyKey)
                    .map(this::toView)
                    .orElseThrow(() -> e);
        }
        saveSplits(expense.getId(), shares);
        return toView(expense);
    }

    /**
     * Creates one occurrence of a recurring bill from shares that were worked out when the rule was made.
     * The idempotency key (rule id + occurrence number) makes a re-run of the daily job harmless.
     */
    @Transactional
    public ExpenseView createFromRecurring(Long groupId, Long paidBy, long amountPaise, String description,
                                            SplitType splitType, java.time.LocalDate date,
                                            Map<Long, Long> shares, String idempotencyKey) {
        var existing = expenses.findByGroupIdAndIdempotencyKey(groupId, idempotencyKey);
        if (existing.isPresent()) {
            return toView(existing.get());
        }
        access.requireMember(groupId, paidBy);
        shares.keySet().forEach(userId -> access.requireMember(groupId, userId));
        Expense expense = expenses.save(
                new Expense(groupId, paidBy, amountPaise, description, splitType, date, idempotencyKey));
        saveSplits(expense.getId(), shares);
        return toView(expense);
    }

    @Transactional(readOnly = true)
    public PageView<ExpenseView> list(Long groupId, Long requesterId, int page, int size) {
        access.requireMember(groupId, requesterId);
        Page<Expense> result = expenses.findByGroupIdOrderByExpenseDateDescIdDesc(
                groupId, PageRequest.of(page, size));
        List<ExpenseView> views = result.getContent().stream().map(this::toView).toList();
        return new PageView<>(views, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public ExpenseView update(Long expenseId, Long requesterId, UpdateExpenseRequest req) {
        Expense expense = loadExpense(expenseId);
        access.requireEditor(expense.getGroupId(), requesterId, expense.getPaidBy());

        Map<Long, Long> shares = computeShares(req.amountPaise(), req.splitType(),
                req.participantUserIds(), req.exactShares(), req.percentageShares());
        shares.keySet().forEach(userId -> access.requireMember(expense.getGroupId(), userId));

        expense.setAmount(req.amountPaise());
        expense.setDescription(req.description().trim());
        expense.setSplitType(req.splitType());
        expense.setExpenseDate(req.expenseDate());

        splits.deleteByExpenseId(expenseId);
        splits.flush(); // run the DELETE before the INSERTs, or the unique (expense, user) rule can trip
        saveSplits(expenseId, shares);
        return toView(expense);
    }

    @Transactional
    public void delete(Long expenseId, Long requesterId) {
        Expense expense = loadExpense(expenseId);
        access.requireEditor(expense.getGroupId(), requesterId, expense.getPaidBy());
        splits.deleteByExpenseId(expenseId);
        expenses.delete(expense);
    }

    /** Turns the three possible ways of describing a split into exact paise per person (and validates them). */
    public Map<Long, Long> computeShares(long amountPaise, SplitType type, List<Long> participants,
                                           List<ExpenseDtos.ShareInput> exact,
                                           List<ExpenseDtos.PercentageInput> percentages) {
        return switch (type) {
            case EQUAL -> {
                if (participants == null || participants.isEmpty()) {
                    throw new BadRequestException("EQUAL split needs participantUserIds");
                }
                yield SplitCalculator.equal(amountPaise, participants);
            }
            case EXACT -> {
                if (exact == null || exact.isEmpty()) {
                    throw new BadRequestException("EXACT split needs exactShares");
                }
                yield SplitCalculator.exact(amountPaise, ExpenseDtos.toExactMap(exact));
            }
            case PERCENTAGE -> {
                if (percentages == null || percentages.isEmpty()) {
                    throw new BadRequestException("PERCENTAGE split needs percentageShares");
                }
                yield SplitCalculator.percentage(amountPaise, ExpenseDtos.toPercentageMap(percentages));
            }
        };
    }

    private void saveSplits(Long expenseId, Map<Long, Long> shares) {
        shares.forEach((userId, amount) -> splits.save(new ExpenseSplit(expenseId, userId, amount)));
    }

    private Expense loadExpense(Long id) {
        return expenses.findById(id).orElseThrow(() -> new NotFoundException("Expense not found"));
    }

    private ExpenseView toView(Expense e) {
        List<SplitView> splitViews = splits.findByExpenseId(e.getId()).stream()
                .map(s -> new SplitView(s.getUserId(), s.getShareAmount()))
                .toList();
        return new ExpenseView(e.getId(), e.getGroupId(), e.getPaidBy(), e.getAmount(), e.getDescription(),
                e.getSplitType(), e.getExpenseDate(), e.getCreatedAt(), splitViews,
                receipts.existsByExpenseId(e.getId()));
    }
}
