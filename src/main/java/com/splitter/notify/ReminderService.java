package com.splitter.notify;

import com.splitter.common.Money;
import com.splitter.group.ExpenseGroup;
import com.splitter.group.ExpenseGroupRepository;
import com.splitter.settlement.BalanceService;
import com.splitter.settlement.DebtSimplifier;
import com.splitter.settlement.SimplifiedPayment;
import com.splitter.summary.SummaryDtos.CategoryTotal;
import com.splitter.summary.SummaryDtos.MemberTotals;
import com.splitter.summary.SummaryDtos.MonthlySummary;
import com.splitter.summary.SummaryService;
import com.splitter.user.User;
import com.splitter.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.IsoFields;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The two emails: a weekly "here is who you owe" nudge and a monthly group summary.
 *
 * How duplicates are prevented: before sending, a row is inserted into reminder_log with a unique key of
 * (group, person, kind, week-or-month). If that insert fails, someone already got this email, so we skip.
 * If the send itself fails, the row is deleted again so tomorrow's run retries. Nobody gets an email twice
 * even if the job runs twice, and a missed day just means it goes out the next day.
 *
 * This class is deliberately not @Transactional: each step commits on its own, so one failed email cannot
 * undo the log rows of the others.
 */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    /** Below ₹1 isn't worth an email. */
    static final long MIN_REMINDER_PAISE = 100;

    private final ExpenseGroupRepository groups;
    private final UserRepository users;
    private final BalanceService balances;
    private final SummaryService summaries;
    private final ReminderLogRepository reminderLog;
    private final EmailSender email;
    private final String appUrl;

    public ReminderService(ExpenseGroupRepository groups, UserRepository users, BalanceService balances,
                            SummaryService summaries, ReminderLogRepository reminderLog, EmailSender email,
                            @Value("${app.public-url:}") String appUrl) {
        this.groups = groups;
        this.users = users;
        this.balances = balances;
        this.summaries = summaries;
        this.reminderLog = reminderLog;
        this.email = email;
        this.appUrl = appUrl == null ? "" : appUrl.trim();
    }

    /** Emails each person who still owes money in a group, at most once per ISO week per group. */
    public int sendDebtReminders(LocalDate today) {
        String week = today.get(IsoFields.WEEK_BASED_YEAR) + "-W"
                + String.format(Locale.ROOT, "%02d", today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
        int sent = 0;
        for (ExpenseGroup group : groups.findAll()) {
            try {
                sent += remindGroup(group, week);
            } catch (RuntimeException e) {
                log.warn("Debt reminders failed for group {}: {}", group.getId(), e.toString());
            }
        }
        return sent;
    }

    private int remindGroup(ExpenseGroup group, String week) {
        Map<Long, Long> net = balances.netBalances(group.getId());
        List<SimplifiedPayment> payments = DebtSimplifier.simplify(net);
        Map<Long, List<SimplifiedPayment>> byPayer = payments.stream()
                .collect(Collectors.groupingBy(SimplifiedPayment::fromUserId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, User> people = usersById(net.keySet());

        int sent = 0;
        for (Map.Entry<Long, List<SimplifiedPayment>> entry : byPayer.entrySet()) {
            User payer = people.get(entry.getKey());
            long total = entry.getValue().stream().mapToLong(SimplifiedPayment::amountPaise).sum();
            if (payer == null || !payer.isEmailReminders() || total < MIN_REMINDER_PAISE) {
                continue;
            }
            ReminderLog claimed = claim(group.getId(), payer.getId(), "DEBT", week);
            if (claimed == null) {
                continue;
            }
            StringBuilder body = new StringBuilder();
            body.append("Hi ").append(payer.getName()).append(",\n\n");
            body.append("A quick reminder from Splitter. In \"").append(group.getName())
                    .append("\" you can settle up with:\n\n");
            for (SimplifiedPayment p : entry.getValue()) {
                User to = people.get(p.toUserId());
                body.append("  - Pay ").append(to == null ? "someone" : to.getName()).append(" ₹")
                        .append(Money.format(p.amountPaise())).append('\n');
            }
            body.append("\nOnce you have paid, record it in the app so they can confirm it.\n");
            appendFooter(body, "a weekly reminder");
            if (deliver(payer, "You owe ₹" + Money.format(total) + " in " + group.getName(), body.toString(),
                    claimed, "debt-" + group.getId() + "-" + payer.getId() + "-" + week)) {
                sent++;
            }
        }
        return sent;
    }

    /** Emails every member last month's summary for each group that had spending, once per month. */
    public int sendMonthlySummaries(LocalDate today) {
        YearMonth last = YearMonth.from(today).minusMonths(1);
        int sent = 0;
        for (ExpenseGroup group : groups.findAll()) {
            try {
                sent += summariseGroup(group, last);
            } catch (RuntimeException e) {
                log.warn("Monthly summary failed for group {}: {}", group.getId(), e.toString());
            }
        }
        return sent;
    }

    private int summariseGroup(ExpenseGroup group, YearMonth month) {
        MonthlySummary summary = summaries.compute(group.getId(), month);
        if (summary.expenseCount() == 0) {
            return 0;
        }
        Map<Long, User> people = usersById(
                summary.members().stream().map(MemberTotals::userId).collect(Collectors.toSet()));
        String monthName = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear();

        int sent = 0;
        for (MemberTotals member : summary.members()) {
            User user = people.get(member.userId());
            if (user == null || !user.isEmailReminders()) {
                continue;
            }
            ReminderLog claimed = claim(group.getId(), user.getId(), "MONTHLY", month.toString());
            if (claimed == null) {
                continue;
            }
            StringBuilder body = new StringBuilder();
            body.append("Hi ").append(user.getName()).append(",\n\n");
            body.append("Here is how \"").append(group.getName()).append("\" spent in ").append(monthName).append(":\n\n");
            body.append("  Total spent: ₹").append(Money.format(summary.totalPaise()))
                    .append(" across ").append(summary.expenseCount()).append(" expenses\n");
            if (summary.previousMonthTotalPaise() > 0) {
                body.append("  The month before: ₹").append(Money.format(summary.previousMonthTotalPaise())).append('\n');
            }
            body.append("  You paid: ₹").append(Money.format(member.paidPaise())).append('\n');
            body.append("  Your share: ₹").append(Money.format(member.sharePaise())).append("\n\n");
            body.append("Where it went:\n");
            for (CategoryTotal c : summary.categories()) {
                body.append("  - ").append(c.label()).append(": ₹").append(Money.format(c.totalPaise())).append('\n');
            }
            appendFooter(body, "a monthly summary");
            if (deliver(user, group.getName() + " summary for " + monthName, body.toString(), claimed,
                    "monthly-" + group.getId() + "-" + user.getId() + "-" + month)) {
                sent++;
            }
        }
        return sent;
    }

    private void appendFooter(StringBuilder body, String what) {
        if (!appUrl.isEmpty()) {
            body.append("Open Splitter: ").append(appUrl).append('\n');
        }
        body.append("\nThis is ").append(what).append(". You can turn these emails off on your profile page in the app.\n");
    }

    /** Sends the email; if that fails, releases the claim so the next run tries again. */
    private boolean deliver(User to, String subject, String body, ReminderLog claimed, String dedupeKey) {
        try {
            email.send(to.getEmail(), subject, body, dedupeKey);
            return true;
        } catch (RuntimeException e) {
            log.warn("Could not send email to user {}: {}", to.getId(), e.getMessage());
            reminderLog.delete(claimed);
            return false;
        }
    }

    /** Returns the new log row, or null if this email was already sent (or is being sent) for this period. */
    private ReminderLog claim(Long groupId, Long userId, String kind, String periodKey) {
        if (reminderLog.existsByGroupIdAndUserIdAndKindAndPeriodKey(groupId, userId, kind, periodKey)) {
            return null;
        }
        try {
            return reminderLog.saveAndFlush(new ReminderLog(groupId, userId, kind, periodKey));
        } catch (DataIntegrityViolationException e) {
            return null;
        }
    }

    private Map<Long, User> usersById(Iterable<Long> ids) {
        Map<Long, User> map = new HashMap<>();
        for (User u : users.findAllById(ids)) {
            map.put(u.getId(), u);
        }
        return map;
    }
}
