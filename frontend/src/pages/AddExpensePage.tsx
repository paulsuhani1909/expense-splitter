import { useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useAttachReceipt, useCreateExpense, useCreateRecurring, useGroup, type CreateExpenseInput } from '../api/hooks';
import { rupeesToPaise } from '../api/money';
import { useAuth } from '../auth/AuthContext';
import { Avatar } from '../components/Avatar';
import { ErrorText } from '../components/ErrorText';
import type { Frequency, SplitType } from '../api/types';

interface ParticipantState {
  selected: boolean;
  exactRupees: string;
  percentage: string;
}

function todayIsoDate(): string {
  return new Date().toISOString().slice(0, 10);
}

export function AddExpensePage() {
  const { groupId: groupIdParam } = useParams();
  const groupId = Number(groupIdParam);
  const navigate = useNavigate();
  const { user } = useAuth();
  const group = useGroup(groupId);
  const createExpense = useCreateExpense(groupId);
  const createRecurring = useCreateRecurring(groupId);
  const attachReceipt = useAttachReceipt(groupId);
  const [repeat, setRepeat] = useState<'NONE' | Frequency>('NONE');
  const [receipt, setReceipt] = useState<File | null>(null);

  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [date, setDate] = useState(todayIsoDate());
  const [paidBy, setPaidBy] = useState<number | ''>('');
  const [splitType, setSplitType] = useState<SplitType>('EQUAL');
  const [participants, setParticipants] = useState<Record<number, ParticipantState>>({});
  const [formError, setFormError] = useState<string | null>(null);

  const members = group.data?.members ?? [];

  // Lazily default paidBy to the current user, and every member selected, once the group loads.
  useMemo(() => {
    if (group.data && paidBy === '') {
      setPaidBy(user?.id ?? group.data.members[0]?.userId ?? '');
      const initial: Record<number, ParticipantState> = {};
      group.data.members.forEach((m) => {
        initial[m.userId] = { selected: true, exactRupees: '', percentage: '' };
      });
      setParticipants(initial);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [group.data]);

  function updateParticipant(userId: number, patch: Partial<ParticipantState>) {
    setParticipants((prev) => ({ ...prev, [userId]: { ...prev[userId], ...patch } }));
  }

  const amountPaise = rupeesToPaise(amount);

  // Live running totals so the person can see they balance before submitting.
  const exactTotalPaise = Object.entries(participants)
    .filter(([, p]) => p.selected)
    .reduce((sum, [, p]) => sum + (rupeesToPaise(p.exactRupees) ?? 0), 0);
  const percentageTotal = Object.entries(participants)
    .filter(([, p]) => p.selected)
    .reduce((sum, [, p]) => sum + (Number(p.percentage) || 0), 0);

  const saving = createExpense.isPending || createRecurring.isPending || attachReceipt.isPending;

  function goBack() {
    navigate(`/groups/${groupId}`);
  }

  /** Saves a one-off expense (and its receipt), or a repeating rule when "Repeat" is chosen. */
  function submit(body: CreateExpenseInput) {
    setFormError(null);
    if (repeat !== 'NONE') {
      const { expenseDate, ...rest } = body;
      createRecurring.mutate({ ...rest, frequency: repeat, startDate: expenseDate }, { onSuccess: goBack });
      return;
    }
    createExpense.mutate(body, {
      onSuccess: (expense) => {
        if (!receipt) {
          goBack();
          return;
        }
        attachReceipt.mutate(
          { expenseId: expense.id, file: receipt },
          {
            onSuccess: goBack,
            onError: () => {
              window.alert('The expense was saved, but the receipt could not be uploaded. You can add it from the expense list.');
              goBack();
            },
          },
        );
      },
    });
  }

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);

    if (amountPaise === null || amountPaise <= 0) {
      setFormError('Enter a valid amount, like 1000 or 1000.50');
      return;
    }
    if (!description.trim()) {
      setFormError('Add a short description');
      return;
    }
    const selectedIds = Object.entries(participants)
      .filter(([, p]) => p.selected)
      .map(([id]) => Number(id));
    if (selectedIds.length === 0) {
      setFormError('Select at least one participant');
      return;
    }

    if (splitType === 'EQUAL') {
      submit(
        {
          amountPaise,
          description: description.trim(),
          splitType,
          expenseDate: date,
          paidBy: paidBy === '' ? undefined : paidBy,
          participantUserIds: selectedIds,
        },
      );
      return;
    }

    if (splitType === 'EXACT') {
      if (exactTotalPaise !== amountPaise) {
        setFormError(`Shares must add up to the total. They currently add up to ₹${(exactTotalPaise / 100).toFixed(2)}.`);
        return;
      }
      submit(
        {
          amountPaise,
          description: description.trim(),
          splitType,
          expenseDate: date,
          paidBy: paidBy === '' ? undefined : paidBy,
          exactShares: selectedIds.map((id) => ({
            userId: id,
            amountPaise: rupeesToPaise(participants[id].exactRupees) ?? 0,
          })),
        },
      );
      return;
    }

    // PERCENTAGE
    if (Math.abs(percentageTotal - 100) > 0.01) {
      setFormError(`Percentages must add up to 100. They currently add up to ${percentageTotal}.`);
      return;
    }
    submit(
      {
        amountPaise,
        description: description.trim(),
        splitType,
        expenseDate: date,
        paidBy: paidBy === '' ? undefined : paidBy,
        percentageShares: selectedIds.map((id) => ({
          userId: id,
          percentage: Number(participants[id].percentage) || 0,
        })),
      },
    );
  }

  return (
    <>
      <header className="topbar">
        <Link to={`/groups/${groupId}`} className="link-button">
          ‹ Cancel
        </Link>
        <h1>Add expense</h1>
        <span style={{ width: 50 }} />
      </header>
      <main className="page">
        {group.isLoading && <p className="muted">Loading…</p>}
        {group.data && (
          <form onSubmit={handleSubmit} className="card">
            <div className="field">
              <label htmlFor="amount">Amount (₹)</label>
              <input
                id="amount"
                inputMode="decimal"
                placeholder="1000.00"
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                autoFocus
              />
            </div>
            <div className="field">
              <label htmlFor="description">Description</label>
              <input
                id="description"
                placeholder="Groceries"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
              />
            </div>
            <div className="row">
              <div className="field">
                <label htmlFor="date">Date</label>
                <input id="date" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
              </div>
              <div className="field">
                <label htmlFor="paidBy">Paid by</label>
                <select id="paidBy" value={paidBy} onChange={(e) => setPaidBy(Number(e.target.value))}>
                  {members.map((m) => (
                    <option key={m.userId} value={m.userId}>
                      {m.userId === user?.id ? 'You' : m.name}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="field">
              <label htmlFor="splitType">Split</label>
              <select id="splitType" value={splitType} onChange={(e) => setSplitType(e.target.value as SplitType)}>
                <option value="EQUAL">Equally</option>
                <option value="EXACT">By exact amount</option>
                <option value="PERCENTAGE">By percentage</option>
              </select>
            </div>

            <div className="field">
              <label>Participants</label>
              {members.map((m) => {
                const p = participants[m.userId] ?? { selected: false, exactRupees: '', percentage: '' };
                return (
                  <div key={m.userId} className="checkbox-row">
                    <input
                      type="checkbox"
                      checked={p.selected}
                      onChange={(e) => updateParticipant(m.userId, { selected: e.target.checked })}
                    />
                    <Avatar id={m.userId} name={m.name} size={30} />
                    <span style={{ flex: 1 }}>{m.userId === user?.id ? 'You' : m.name}</span>
                    {splitType === 'EXACT' && p.selected && (
                      <input
                        style={{ width: 90 }}
                        inputMode="decimal"
                        placeholder="₹"
                        value={p.exactRupees}
                        onChange={(e) => updateParticipant(m.userId, { exactRupees: e.target.value })}
                      />
                    )}
                    {splitType === 'PERCENTAGE' && p.selected && (
                      <input
                        style={{ width: 70 }}
                        inputMode="decimal"
                        placeholder="%"
                        value={p.percentage}
                        onChange={(e) => updateParticipant(m.userId, { percentage: e.target.value })}
                      />
                    )}
                  </div>
                );
              })}
              {splitType === 'EXACT' && amountPaise !== null && (
                <p className="muted">
                  Shares total ₹{(exactTotalPaise / 100).toFixed(2)} of ₹{(amountPaise / 100).toFixed(2)}
                </p>
              )}
              {splitType === 'PERCENTAGE' && <p className="muted">Percentages total {percentageTotal}% of 100%</p>}
            </div>

            <div className="field">
              <label htmlFor="repeat">Repeat</label>
              <select id="repeat" value={repeat} onChange={(e) => setRepeat(e.target.value as 'NONE' | Frequency)}>
                <option value="NONE">Does not repeat</option>
                <option value="MONTHLY">Every month</option>
                <option value="WEEKLY">Every week</option>
              </select>
              {repeat !== 'NONE' && (
                <p className="muted">
                  Starts on the date above, then is added automatically. You can stop it from the Insights tab.
                </p>
              )}
            </div>

            {repeat === 'NONE' && (
              <div className="field">
                <label htmlFor="receipt">Receipt (optional)</label>
                <input
                  id="receipt"
                  type="file"
                  accept="image/jpeg,image/png,image/webp,application/pdf"
                  onChange={(e) => setReceipt(e.target.files?.[0] ?? null)}
                />
                <p className="muted">A photo or PDF, up to 2 MB.</p>
              </div>
            )}

            {formError && <p className="error-text">{formError}</p>}
            <ErrorText error={createExpense.error ?? createRecurring.error} />
            <button className="btn" type="submit" disabled={saving}>
              {saving ? 'Saving…' : repeat === 'NONE' ? 'Save expense' : 'Save repeating expense'}
            </button>
          </form>
        )}
      </main>
    </>
  );
}
