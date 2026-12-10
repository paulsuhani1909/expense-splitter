package com.splitter.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Reduces a group's net balances to the smallest list of payments that settles everyone up.
 *
 * Greedy method: repeatedly match whoever is owed the most against whoever owes the most, and let the
 * smaller of the two amounts change hands. Each step fully settles at least one person, so a group of n
 * people with nonzero balances needs at most n - 1 payments. This is NOT always the true minimum -- the
 * exact minimum is an NP-hard subset-sum problem -- but it is simple, fast, and close to optimal in
 * practice, which is the right trade for a roommate app.
 *
 * Pure and stateless: no database access, so it is trivial to unit test (see DebtSimplifierTest).
 */
public final class DebtSimplifier {

    private DebtSimplifier() {
    }

    /**
     * @param netBalancesPaise userId -> net balance in paise (positive = they are owed money,
     *                         negative = they owe money, zero = settled up / ignored)
     * @return the payments to make, in no particular order
     */
    public static List<SimplifiedPayment> simplify(Map<Long, Long> netBalancesPaise) {
        PriorityQueue<Map.Entry<Long, Long>> creditors = new PriorityQueue<>(
                (a, b) -> Long.compare(b.getValue(), a.getValue()));
        PriorityQueue<Map.Entry<Long, Long>> debtors = new PriorityQueue<>(
                (a, b) -> Long.compare(b.getValue(), a.getValue()));

        for (Map.Entry<Long, Long> entry : netBalancesPaise.entrySet()) {
            long balance = entry.getValue();
            if (balance > 0) {
                creditors.add(Map.entry(entry.getKey(), balance));
            } else if (balance < 0) {
                debtors.add(Map.entry(entry.getKey(), -balance));
            }
        }

        List<SimplifiedPayment> payments = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            Map.Entry<Long, Long> creditor = creditors.poll();
            Map.Entry<Long, Long> debtor = debtors.poll();

            long amount = Math.min(creditor.getValue(), debtor.getValue());
            payments.add(new SimplifiedPayment(debtor.getKey(), creditor.getKey(), amount));

            long creditorRemainder = creditor.getValue() - amount;
            long debtorRemainder = debtor.getValue() - amount;
            if (creditorRemainder > 0) {
                creditors.add(Map.entry(creditor.getKey(), creditorRemainder));
            }
            if (debtorRemainder > 0) {
                debtors.add(Map.entry(debtor.getKey(), debtorRemainder));
            }
        }
        return payments;
    }
}
