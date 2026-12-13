import { useState, type FormEvent } from 'react';
import {
  useConfirmSettlement,
  useCreateSettlement,
  useSettlements,
  useUpiLink,
} from '../../api/hooks';
import { paiseToRupeeString, rupeesToPaise } from '../../api/money';
import type { GroupView, User } from '../../api/types';
import { ErrorText } from '../../components/ErrorText';

export function SettleTab({ groupId, group, me }: { groupId: number; group: GroupView; me?: User }) {
  const settlements = useSettlements(groupId);
  const createSettlement = useCreateSettlement(groupId);
  const confirmSettlement = useConfirmSettlement(groupId);
  const upiLink = useUpiLink();

  const [toUserId, setToUserId] = useState<number | ''>('');
  const [amount, setAmount] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [linkBySettlement, setLinkBySettlement] = useState<Record<number, string>>({});

  const pendingToSelected =
    toUserId !== '' &&
    (settlements.data?.find(
      (x) => x.status === 'PENDING' && x.fromUserId === me?.id && x.toUserId === toUserId,
    ) ?? null);

  const others = group.members.filter((m) => m.userId !== me?.id);
  const memberName = (userId: number) => group.members.find((m) => m.userId === userId)?.name ?? '…';

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    const paise = rupeesToPaise(amount);
    if (paise === null || paise <= 0) {
      setFormError('Enter a valid amount, like 250 or 250.50');
      return;
    }
    if (toUserId === '') {
      setFormError('Pick who you paid');
      return;
    }
    if (pendingToSelected) {
      setFormError('You already have a payment waiting for confirmation. Wait for them to confirm it first.');
      return;
    }
    createSettlement.mutate(
      { toUserId, amountPaise: paise },
      { onSuccess: () => setAmount('') },
    );
  }

  function handleUpiLink(settlementId: number) {
    upiLink.mutate(settlementId, {
      onSuccess: (data) => setLinkBySettlement((prev) => ({ ...prev, [settlementId]: data.url })),
    });
  }

  return (
    <div>
      <div className="card">
        <h3>Record a payment</h3>
        <p className="muted" style={{ marginTop: -6, marginBottom: 14 }}>
          Paid a roommate back outside the app? Log it here -- they'll need to confirm it before your
          balance updates.
        </p>
        <form onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="toUser">Paid to</label>
            <select
              id="toUser"
              value={toUserId}
              onChange={(e) => setToUserId(e.target.value ? Number(e.target.value) : '')}
            >
              <option value="">Select a person…</option>
              {others.map((m) => (
                <option key={m.userId} value={m.userId}>
                  {m.name}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="amount">Amount (₹)</label>
            <input
              id="amount"
              inputMode="decimal"
              placeholder="250.00"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
            />
          </div>
          {pendingToSelected && (
            <p className="muted" style={{ marginBottom: 12 }}>
              You already recorded {paiseToRupeeString(pendingToSelected.amountPaise)} to {memberName(Number(toUserId))}.
              Wait for them to confirm it before recording another.
            </p>
          )}
          <ErrorText error={createSettlement.error} />
          {formError && <p className="error-text">{formError}</p>}
          <button className="btn" type="submit" disabled={createSettlement.isPending || !!pendingToSelected}>
            {createSettlement.isPending ? 'Saving…' : 'Record payment'}
          </button>
        </form>
      </div>

      <div className="card">
        <h3>Settlement history</h3>
        {settlements.isLoading && <p className="muted">Loading…</p>}
        {settlements.data && settlements.data.length === 0 && <p className="muted">No settlements yet.</p>}
        {settlements.data?.map((s) => (
          <div key={s.id} className="list-item" style={{ alignItems: 'flex-start' }}>
            <div>
              <div>
                {s.fromUserId === me?.id ? 'You' : memberName(s.fromUserId)} paid{' '}
                {s.toUserId === me?.id ? 'you' : memberName(s.toUserId)}
              </div>
              <div className="amount">{paiseToRupeeString(s.amountPaise)}</div>
              {linkBySettlement[s.id] && (
                <a className="muted" href={linkBySettlement[s.id]}>
                  Open in UPI app
                </a>
              )}
            </div>
            <div style={{ textAlign: 'right' }}>
              <span className={`badge ${s.status === 'CONFIRMED' ? 'confirmed' : 'pending'}`}>
                {s.status}
              </span>
              <div style={{ marginTop: 6 }}>
                {s.status === 'PENDING' && s.toUserId === me?.id && (
                  <button
                    className="link-button"
                    onClick={() => confirmSettlement.mutate(s.id)}
                    disabled={confirmSettlement.isPending}
                  >
                    Confirm received
                  </button>
                )}
                {s.status === 'PENDING' && s.fromUserId === me?.id && !linkBySettlement[s.id] && (
                  <button
                    className="link-button"
                    onClick={() => handleUpiLink(s.id)}
                    disabled={upiLink.isPending}
                  >
                    Get UPI link
                  </button>
                )}
              </div>
            </div>
          </div>
        ))}
        <ErrorText error={upiLink.error} />
      </div>
    </div>
  );
}
