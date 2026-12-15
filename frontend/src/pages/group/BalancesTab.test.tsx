import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as hooks from '../../api/hooks';
import type { SettlementView, SimplifiedPaymentView, User } from '../../api/types';
import { BalancesTab } from './BalancesTab';

vi.mock('../../api/hooks');

const me: User = { id: 1, name: 'Suhani', email: 'suhani@example.com', upiId: null, emailReminders: true };

const iOweAsha: SimplifiedPaymentView = {
  fromUserId: 1,
  fromName: 'Suhani',
  toUserId: 2,
  toName: 'Asha',
  amountPaise: 17400,
};

function settlement(overrides: Partial<SettlementView>): SettlementView {
  return {
    id: 10,
    groupId: 1,
    fromUserId: 1,
    toUserId: 2,
    amountPaise: 17400,
    status: 'PENDING',
    createdAt: '2026-12-01T10:00:00Z',
    settledAt: null,
    ...overrides,
  };
}

const mutate = vi.fn();

function setup({
  payments = [iOweAsha],
  settlements = [] as SettlementView[],
  isPending = false,
}: {
  payments?: SimplifiedPaymentView[];
  settlements?: SettlementView[];
  isPending?: boolean;
} = {}) {
  vi.mocked(hooks.useBalances).mockReturnValue({
    data: [
      { userId: 1, name: 'Suhani', netBalancePaise: -17400 },
      { userId: 2, name: 'Asha', netBalancePaise: 17400 },
    ],
    isLoading: false,
  } as unknown as ReturnType<typeof hooks.useBalances>);
  vi.mocked(hooks.useSimplify).mockReturnValue({
    data: { payments },
    isLoading: false,
  } as unknown as ReturnType<typeof hooks.useSimplify>);
  vi.mocked(hooks.useSettlements).mockReturnValue({
    data: settlements,
    isLoading: false,
  } as unknown as ReturnType<typeof hooks.useSettlements>);
  vi.mocked(hooks.useCreateSettlement).mockReturnValue({
    mutate,
    isPending,
  } as unknown as ReturnType<typeof hooks.useCreateSettlement>);

  return render(<BalancesTab groupId={1} me={me} />);
}

describe('BalancesTab', () => {
  beforeEach(() => {
    mutate.mockReset();
  });

  it('shows who owes what, with "You" for the signed-in user', () => {
    setup();
    expect(screen.getByText('You')).toBeInTheDocument();
    expect(screen.getByText('owes ₹174.00')).toBeInTheDocument();
    expect(screen.getByText('is owed ₹174.00')).toBeInTheDocument();
  });

  it('lets me record a suggested payment, sending exact paise', async () => {
    setup();
    await userEvent.click(screen.getByRole('button', { name: 'Record' }));
    expect(mutate).toHaveBeenCalledTimes(1);
    expect(mutate).toHaveBeenCalledWith({ toUserId: 2, amountPaise: 17400 });
  });

  it('does not offer Record for payments somebody else has to make', () => {
    setup({
      payments: [{ fromUserId: 2, fromName: 'Asha', toUserId: 1, toName: 'Suhani', amountPaise: 5000 }],
    });
    expect(screen.queryByRole('button', { name: 'Record' })).not.toBeInTheDocument();
  });

  it('replaces Record with a waiting message once a payment to that person is pending', () => {
    // This is the duplicate-settlement fix: four clicks used to create four settlements.
    setup({ settlements: [settlement({ status: 'PENDING' })] });
    expect(screen.queryByRole('button', { name: 'Record' })).not.toBeInTheDocument();
    expect(screen.getByText('Waiting for Asha to confirm')).toBeInTheDocument();
  });

  it('still offers Record when the earlier payment was already confirmed', () => {
    setup({ settlements: [settlement({ status: 'CONFIRMED', settledAt: '2026-12-02T10:00:00Z' })] });
    expect(screen.getByRole('button', { name: 'Record' })).toBeInTheDocument();
    expect(screen.queryByText(/Waiting for/)).not.toBeInTheDocument();
  });

  it('ignores pending payments to other people, or from other people', () => {
    setup({
      settlements: [
        settlement({ id: 11, toUserId: 3 }), // I paid someone else
        settlement({ id: 12, fromUserId: 2, toUserId: 1 }), // Asha paid me
      ],
    });
    expect(screen.getByRole('button', { name: 'Record' })).toBeInTheDocument();
  });

  it('disables the button and shows Saving while a request is in flight', () => {
    setup({ isPending: true });
    expect(screen.getByRole('button', { name: 'Saving…' })).toBeDisabled();
  });

  it('celebrates when nobody owes anything', () => {
    setup({ payments: [] });
    expect(screen.getByText(/Everyone is settled up/)).toBeInTheDocument();
  });
});
