import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as hooks from '../../api/hooks';
import type { GroupView, SettlementView, User } from '../../api/types';
import { SettleTab } from './SettleTab';

vi.mock('../../api/hooks');

const me: User = { id: 1, name: 'Suhani', email: 'suhani@example.com', upiId: null, emailReminders: true };

const group: GroupView = {
  id: 1,
  name: 'Flat 4B',
  currency: 'INR',
  createdAt: '2026-12-01T10:00:00Z',
  members: [
    { userId: 1, name: 'Suhani', email: 'suhani@example.com', role: 'ADMIN' },
    { userId: 2, name: 'Asha', email: 'asha@example.com', role: 'MEMBER' },
    { userId: 3, name: 'Ben', email: 'ben@example.com', role: 'MEMBER' },
  ],
};

const pendingToAsha: SettlementView = {
  id: 10,
  groupId: 1,
  fromUserId: 1,
  toUserId: 2,
  amountPaise: 17400,
  status: 'PENDING',
  createdAt: '2026-12-01T10:00:00Z',
  settledAt: null,
};

const createMutate = vi.fn();
const confirmMutate = vi.fn();

function setup(settlements: SettlementView[] = []) {
  vi.mocked(hooks.useSettlements).mockReturnValue({
    data: settlements,
    isLoading: false,
  } as unknown as ReturnType<typeof hooks.useSettlements>);
  vi.mocked(hooks.useCreateSettlement).mockReturnValue({
    mutate: createMutate,
    isPending: false,
    error: null,
  } as unknown as ReturnType<typeof hooks.useCreateSettlement>);
  vi.mocked(hooks.useConfirmSettlement).mockReturnValue({
    mutate: confirmMutate,
    isPending: false,
  } as unknown as ReturnType<typeof hooks.useConfirmSettlement>);
  vi.mocked(hooks.useUpiLink).mockReturnValue({
    mutate: vi.fn(),
    isPending: false,
    error: null,
  } as unknown as ReturnType<typeof hooks.useUpiLink>);

  return render(<SettleTab groupId={1} group={group} me={me} />);
}

describe('SettleTab', () => {
  beforeEach(() => {
    createMutate.mockReset();
    confirmMutate.mockReset();
  });

  it('only lists the other members as people I can pay', () => {
    setup();
    const options = screen.getAllByRole('option').map((o) => o.textContent);
    expect(options).toEqual(['Select a person…', 'Asha', 'Ben']);
  });

  it('submits a valid payment as exact paise', async () => {
    setup();
    await userEvent.selectOptions(screen.getByLabelText('Paid to'), '3');
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '250.50');
    await userEvent.click(screen.getByRole('button', { name: 'Record payment' }));
    expect(createMutate).toHaveBeenCalledTimes(1);
    expect(createMutate.mock.calls[0][0]).toEqual({ toUserId: 3, amountPaise: 25050 });
  });

  it('rejects an invalid amount without calling the server', async () => {
    setup();
    await userEvent.selectOptions(screen.getByLabelText('Paid to'), '3');
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '12.345');
    await userEvent.click(screen.getByRole('button', { name: 'Record payment' }));
    expect(screen.getByText('Enter a valid amount, like 250 or 250.50')).toBeInTheDocument();
    expect(createMutate).not.toHaveBeenCalled();
  });

  it('asks me to pick a person before submitting', async () => {
    setup();
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '100');
    await userEvent.click(screen.getByRole('button', { name: 'Record payment' }));
    expect(screen.getByText('Pick who you paid')).toBeInTheDocument();
    expect(createMutate).not.toHaveBeenCalled();
  });

  it('blocks a second payment to someone who has not confirmed the first', async () => {
    setup([pendingToAsha]);
    await userEvent.selectOptions(screen.getByLabelText('Paid to'), '2');
    expect(screen.getByText(/You already recorded ₹174.00 to Asha/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Record payment' })).toBeDisabled();
  });

  it('allows paying a different person while one payment is pending', async () => {
    setup([pendingToAsha]);
    await userEvent.selectOptions(screen.getByLabelText('Paid to'), '3');
    expect(screen.queryByText(/You already recorded/)).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Record payment' })).toBeEnabled();
  });

  it('lets the recipient confirm, and only the recipient', async () => {
    const toMe: SettlementView = { ...pendingToAsha, id: 20, fromUserId: 2, toUserId: 1 };
    setup([toMe, pendingToAsha]);
    const confirmButtons = screen.getAllByRole('button', { name: 'Confirm received' });
    expect(confirmButtons).toHaveLength(1); // not shown on the payment I made myself
    await userEvent.click(confirmButtons[0]);
    expect(confirmMutate).toHaveBeenCalledWith(20);
  });
});
