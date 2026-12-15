package com.splitter.recurring;

import com.splitter.expense.ExpenseDtos.PercentageInput;
import com.splitter.expense.ExpenseDtos.ShareInput;
import com.splitter.expense.ExpenseDtos.SplitView;
import com.splitter.expense.SplitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public final class RecurringDtos {

    private RecurringDtos() {
    }

    /** Same split fields as a normal expense, plus how often it repeats and when the first one is due. */
    public record CreateRecurringRequest(
            @NotNull @Positive Long amountPaise,
            @NotBlank @Size(max = 255) String description,
            @NotNull SplitType splitType,
            @NotNull Frequency frequency,
            @NotNull LocalDate startDate,
            Long paidBy,
            List<Long> participantUserIds,
            @Valid List<ShareInput> exactShares,
            @Valid List<PercentageInput> percentageShares) {
    }

    public record RecurringView(Long id, Long groupId, Long paidBy, long amountPaise, String description,
                                 SplitType splitType, Frequency frequency, LocalDate nextDueDate, boolean active,
                                 List<SplitView> shares) {
    }
}
