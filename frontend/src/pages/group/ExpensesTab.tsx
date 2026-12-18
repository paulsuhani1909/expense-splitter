import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useAttachReceipt, useDeleteExpense, useExpenses, useRemoveReceipt, openReceipt } from '../../api/hooks';
import { paiseToRupeeString } from '../../api/money';
import type { GroupView, User } from '../../api/types';
import { ErrorText } from '../../components/ErrorText';
import { Icon } from '../../components/Icon';

export function ExpensesTab({ groupId, group, me }: { groupId: number; group: GroupView; me?: User }) {
  const [page, setPage] = useState(0);
  const expenses = useExpenses(groupId, page);
  const deleteExpense = useDeleteExpense(groupId);
  const attach = useAttachReceipt(groupId);
  const removeReceipt = useRemoveReceipt(groupId);
  const [receiptError, setReceiptError] = useState<string | null>(null);

  const memberName = (userId: number) => group.members.find((m) => m.userId === userId)?.name ?? '…';
  const myRole = group.members.find((m) => m.userId === me?.id)?.role;

  function canDelete(paidBy: number): boolean {
    return paidBy === me?.id || myRole === 'ADMIN';
  }

  return (
    <div>
      <Link to={`/groups/${groupId}/expenses/new`} className="btn" style={{ textDecoration: 'none', marginBottom: 16 }}>
        + Add expense
      </Link>

      {expenses.isLoading && <p className="muted">Loading…</p>}
      {expenses.data && expenses.data.items.length === 0 && (
        <div className="empty-state">
          <p className="lead">No expenses yet</p>
          <p>Add the first one and we'll do the maths.</p>
        </div>
      )}

      {expenses.data && expenses.data.items.length > 0 && (
        <div className="card" style={{ padding: 0 }}>
          {expenses.data.items.map((e) => (
            <div key={e.id} className="list-item" style={{ padding: '14px 16px', alignItems: 'center' }}>
              <div className="row-main">
                <span className="emoji-tile"><Icon name="receipt" size={20} /></span>
                <div>
                  <div className="title">{e.description}</div>
                  <div className="muted">
                    {memberName(e.paidBy)} paid · {e.expenseDate}
                    {e.splitType !== 'EQUAL' && ` · ${e.splitType.toLowerCase()}`}
                  </div>
                </div>
              </div>
              <div style={{ textAlign: 'right' }}>
                <div className="amount">{paiseToRupeeString(e.amountPaise)}</div>
                {e.hasReceipt && (
                  <button
                    className="link-button"
                    onClick={() => {
                      setReceiptError(null);
                      openReceipt(e.id).catch(() => setReceiptError('Could not open the receipt.'));
                    }}
                  >
                    Receipt
                  </button>
                )}
                {!e.hasReceipt && canDelete(e.paidBy) && (
                  <label className="link-button" style={{ cursor: 'pointer', display: 'block' }}>
                    Add receipt
                    <input
                      type="file"
                      accept="image/jpeg,image/png,image/webp,application/pdf"
                      style={{ display: 'none' }}
                      onChange={(ev) => {
                        const file = ev.target.files?.[0];
                        ev.target.value = '';
                        if (file && file.size > 2 * 1024 * 1024) {
                          setReceiptError('That file is over 2 MB. Pick a smaller photo or a PDF.');
                        } else if (file) {
                          setReceiptError(null);
                          attach.mutate({ expenseId: e.id, file });
                        }
                      }}
                    />
                  </label>
                )}
                {e.hasReceipt && canDelete(e.paidBy) && (
                  <button
                    className="link-button"
                    onClick={() => {
                      if (confirm('Remove this receipt?')) removeReceipt.mutate(e.id);
                    }}
                  >
                    Remove receipt
                  </button>
                )}
                {canDelete(e.paidBy) && (
                  <button
                    className="link-button"
                    style={{ color: 'var(--negative)', marginTop: 4 }}
                    onClick={() => {
                      if (confirm(`Delete "${e.description}"?`)) deleteExpense.mutate(e.id);
                    }}
                  >
                    Delete
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      <ErrorText error={deleteExpense.error} />
      <ErrorText error={attach.error} />
      <ErrorText error={removeReceipt.error} />
      {receiptError && <p className="error-text">{receiptError}</p>}

      {expenses.data && expenses.data.totalPages > 1 && (
        <div className="row" style={{ marginTop: 12 }}>
          <button
            className="btn btn-secondary btn-small"
            disabled={page === 0}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
          >
            ‹ Newer
          </button>
          <span className="muted" style={{ alignSelf: 'center', textAlign: 'center' }}>
            Page {page + 1} of {expenses.data.totalPages}
          </span>
          <button
            className="btn btn-secondary btn-small"
            disabled={page + 1 >= expenses.data.totalPages}
            onClick={() => setPage((p) => p + 1)}
          >
            Older ›
          </button>
        </div>
      )}
    </div>
  );
}
