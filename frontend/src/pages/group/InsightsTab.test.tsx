import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as hooks from '../../api/hooks';
import type { GroupView, MonthlySummary, RecurringView, User } from '../../api/types';
import { currentMonth, shiftMonth } from '../../ui/flair';
import { InsightsTab } from './InsightsTab';

vi.mock('../../api/hooks');

const me: User = { id: 1, name: 'Suhani', email: 's@example.com', upiId: null, emailReminders: true };
const group: GroupView = {
  id: 7,
  name: 'Flat 4B',
  currency: 'INR',
  createdAt: '2026-01-01T00:00:00Z',
  members: [
    { userId: 1, name: 'Suhani', email: 's@example.com', role: 'ADMIN' },
    { userId: 2, name: 'Asha', email: 'a@example.com', role: 'MEMBER' },
  ],
};

const summary: MonthlySummary = {
  month: '2026-11',
  totalPaise: 50000,
  expenseCount: 3,
  previousMonthTotalPaise: 40000,
  members: [
    { userId: 1, name: 'Suhani', paidPaise: 30000, sharePaise: 25000 },
    { userId: 2, name: 'Asha', paidPaise: 20000, sharePaise: 25000 },
  ],
  categories: [
    { category: 'RENT', label: 'Rent', totalPaise: 30000, count: 1 },
    { category: 'FOOD', label: 'Food', totalPaise: 20000, count: 2 },
  ],
  topExpenses: [{ id: 1, description: 'November rent', amountPaise: 30000, date: '2026-11-01', paidByName: 'Suhani' }],
};

const rule: RecurringView = {
  id: 5,
  groupId: 7,
  paidBy: 1,
  amountPaise: 120000,
  description: 'Rent',
  splitType: 'EQUAL',
  frequency: 'MONTHLY',
  nextDueDate: '2027-01-01',
  active: true,
  shares: [],
};

const stop = vi.fn();

function setup(data: MonthlySummary | undefined, rules: RecurringView[] = []) {
  vi.mocked(hooks.useSummary).mockReturnValue({ data, isLoading: false, isError: false } as never);
  vi.mocked(hooks.useRecurring).mockReturnValue({ data: rules } as never);
  vi.mocked(hooks.useStopRecurring).mockReturnValue({ mutate: stop, error: null } as never);
  render(<InsightsTab groupId={7} group={group} me={me} />);
}

describe('InsightsTab', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('shows the total, the change on last month and the categories', () => {
    setup(summary);
    expect(screen.getByText('₹500.00')).toBeInTheDocument();
    expect(screen.getByText(/3 expenses · Up 25% on the month before/)).toBeInTheDocument();
    expect(screen.getByText(/Rent/, { selector: 'span' })).toBeInTheDocument();
    expect(screen.getByText('November rent')).toBeInTheDocument();
  });

  it('shows an empty state for a month with no spending', () => {
    setup({ ...summary, expenseCount: 0, totalPaise: 0, categories: [], topExpenses: [] });
    expect(screen.getByText(/Nothing spent in/)).toBeInTheDocument();
  });

  it('cannot move past the current month', () => {
    setup(summary);
    expect(screen.getByLabelText('Next month')).toBeDisabled();
  });

  it('asks for the previous month when the back arrow is pressed', async () => {
    setup(summary);
    await userEvent.click(screen.getByLabelText('Previous month'));
    expect(hooks.useSummary).toHaveBeenLastCalledWith(7, shiftMonth(currentMonth(), -1));
  });

  it('lists repeating bills and stops one after confirmation', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    setup(summary, [rule]);
    expect(screen.getByText(/Every month · Suhani pays · next 2027-01-01/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Stop' }));
    expect(stop).toHaveBeenCalledWith(5);
  });

  it('does not stop a repeating bill when the person cancels', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false);
    setup(summary, [rule]);
    await userEvent.click(screen.getByRole('button', { name: 'Stop' }));
    expect(stop).not.toHaveBeenCalled();
  });

  it('downloads the expenses CSV', async () => {
    setup(summary);
    await userEvent.click(screen.getByRole('button', { name: 'Expenses (CSV)' }));
    expect(hooks.downloadCsv).toHaveBeenCalledWith(7, 'expenses', 'Flat 4B-expenses.csv');
  });
});
