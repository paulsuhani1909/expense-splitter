import { useState } from 'react';
import { downloadCsv, useRecurring, useStopRecurring, useSummary } from '../../api/hooks';
import { paiseToRupeeString } from '../../api/money';
import type { GroupView, User } from '../../api/types';
import { ErrorText } from '../../components/ErrorText';
import { categoryEmoji, currentMonth, monthLabel, shiftMonth } from '../../ui/flair';

function changeNote(current: number, previous: number): string | null {
  if (previous <= 0) return null;
  const pct = Math.round(((current - previous) / previous) * 100);
  if (pct === 0) return 'Same as the month before';
  return pct > 0 ? `Up ${pct}% on the month before` : `Down ${Math.abs(pct)}% on the month before`;
}

export function InsightsTab({ groupId, group, me }: { groupId: number; group: GroupView; me?: User }) {
  const thisMonth = currentMonth();
  const [month, setMonth] = useState(thisMonth);
  const summary = useSummary(groupId, month);
  const recurring = useRecurring(groupId);
  const stop = useStopRecurring(groupId);
  const [exportError, setExportError] = useState<string | null>(null);

  const nameOf = (userId: number) => group.members.find((m) => m.userId === userId)?.name ?? '…';
  const myRole = group.members.find((m) => m.userId === me?.id)?.role;
  const data = summary.data;
  const note = data ? changeNote(data.totalPaise, data.previousMonthTotalPaise) : null;
  const biggest = data && data.categories.length > 0 ? data.categories[0].totalPaise : 0;

  async function handleExport(kind: 'expenses' | 'settlements') {
    setExportError(null);
    try {
      await downloadCsv(groupId, kind, `${group.name}-${kind}.csv`);
    } catch {
      setExportError('Could not download the file. Please try again.');
    }
  }

  return (
    <div>
      <div className="month-picker">
        <button className="btn btn-secondary btn-small" aria-label="Previous month" onClick={() => setMonth(shiftMonth(month, -1))}>
          ‹
        </button>
        <strong>{monthLabel(month)}</strong>
        <button
          className="btn btn-secondary btn-small"
          aria-label="Next month"
          disabled={month >= thisMonth}
          onClick={() => setMonth(shiftMonth(month, 1))}
        >
          ›
        </button>
      </div>

      {summary.isLoading && <p className="muted">Loading…</p>}
      {summary.isError && <p className="error-text">Could not load the summary.</p>}

      {data && data.expenseCount === 0 && (
        <div className="empty-state">
          <div className="big">📊</div>
          <p className="lead">Nothing spent in {monthLabel(month)}</p>
          <p>Expenses you add will show up here, grouped by what they were for.</p>
        </div>
      )}

      {data && data.expenseCount > 0 && (
        <>
          <div className="card">
            <div className="muted">Total spent</div>
            <div className="amount big-amount">{paiseToRupeeString(data.totalPaise)}</div>
            <div className="muted">
              {data.expenseCount} {data.expenseCount === 1 ? 'expense' : 'expenses'}
              {note && ` · ${note}`}
            </div>
          </div>

          <div className="card">
            <h3 className="section-title">Where it went</h3>
            {data.categories.map((c) => (
              <div key={c.category} className="category-row">
                <div className="category-head">
                  <span>
                    {categoryEmoji(c.category)} {c.label}
                  </span>
                  <span className="amount">{paiseToRupeeString(c.totalPaise)}</span>
                </div>
                <div className="bar-track" aria-hidden="true">
                  <div className="bar-fill" style={{ width: `${biggest > 0 ? (c.totalPaise / biggest) * 100 : 0}%` }} />
                </div>
              </div>
            ))}
          </div>

          <div className="card">
            <h3 className="section-title">Who paid and who owes</h3>
            {data.members.map((m) => (
              <div key={m.userId} className="list-item">
                <span>{m.userId === me?.id ? 'You' : m.name}</span>
                <span className="muted">
                  paid {paiseToRupeeString(m.paidPaise)} · share {paiseToRupeeString(m.sharePaise)}
                </span>
              </div>
            ))}
          </div>

          {data.topExpenses.length > 0 && (
            <div className="card">
              <h3 className="section-title">Biggest expenses</h3>
              {data.topExpenses.map((t) => (
                <div key={t.id} className="list-item">
                  <span>
                    {t.description}
                    <span className="muted"> · {t.paidByName}</span>
                  </span>
                  <span className="amount">{paiseToRupeeString(t.amountPaise)}</span>
                </div>
              ))}
            </div>
          )}
        </>
      )}

      <div className="card">
        <h3 className="section-title">Repeating bills</h3>
        {recurring.data && recurring.data.length === 0 && (
          <p className="muted">None yet. Choose “Repeat” when you add an expense, like rent or wifi.</p>
        )}
        {recurring.data?.map((r) => (
          <div key={r.id} className="list-item">
            <div>
              <div className="title">{r.description}</div>
              <div className="muted">
                {r.frequency === 'MONTHLY' ? 'Every month' : 'Every week'} · {nameOf(r.paidBy)} pays · next{' '}
                {r.nextDueDate}
              </div>
            </div>
            <div style={{ textAlign: 'right' }}>
              <div className="amount">{paiseToRupeeString(r.amountPaise)}</div>
              {(r.paidBy === me?.id || myRole === 'ADMIN') && (
                <button
                  className="link-button"
                  style={{ color: 'var(--negative)', marginTop: 4 }}
                  onClick={() => {
                    if (confirm(`Stop repeating "${r.description}"? Expenses already added stay.`)) stop.mutate(r.id);
                  }}
                >
                  Stop
                </button>
              )}
            </div>
          </div>
        ))}
        <ErrorText error={stop.error} />
      </div>

      <div className="card">
        <h3 className="section-title">Download for a spreadsheet</h3>
        <div className="row">
          <button className="btn btn-secondary btn-small" onClick={() => handleExport('expenses')}>
            Expenses (CSV)
          </button>
          <button className="btn btn-secondary btn-small" onClick={() => handleExport('settlements')}>
            Settlements (CSV)
          </button>
        </div>
        {exportError && <p className="error-text">{exportError}</p>}
      </div>
    </div>
  );
}
