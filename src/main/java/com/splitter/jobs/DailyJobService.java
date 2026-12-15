package com.splitter.jobs;

import com.splitter.notify.ReminderService;
import com.splitter.recurring.RecurringService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Everything that has to happen "every day". The free host sleeps, so nothing inside the app can be trusted to
 * wake up on a timer; instead a scheduled GitHub Actions workflow calls the protected job endpoint once a day
 * (which also wakes the server). Every step is safe to repeat.
 */
@Service
public class DailyJobService {

    private static final Logger log = LoggerFactory.getLogger(DailyJobService.class);

    public record JobResult(int recurringExpensesCreated, int debtRemindersSent, int monthlySummariesSent) {
    }

    private final RecurringService recurring;
    private final ReminderService reminders;
    private final Clock clock;

    public DailyJobService(RecurringService recurring, ReminderService reminders, Clock clock) {
        this.recurring = recurring;
        this.reminders = reminders;
        this.clock = clock;
    }

    public JobResult run() {
        LocalDate today = LocalDate.now(clock);

        int created = 0;
        for (Long ruleId : recurring.dueRuleIds(today)) {
            try {
                created += recurring.generateDueFor(ruleId, today);
            } catch (RuntimeException e) {
                log.warn("Repeating expense {} failed: {}", ruleId, e.toString());
            }
        }

        int debt = reminders.sendDebtReminders(today);
        int monthly = reminders.sendMonthlySummaries(today);
        log.info("Daily job finished: {} repeating expenses created, {} reminders, {} monthly summaries",
                created, debt, monthly);
        return new JobResult(created, debt, monthly);
    }
}
