import { useBalances, useCreateSettlement, useSettlements, useSimplify } from '../../api/hooks';
import { paiseToRupeeString } from '../../api/money';
import type { User } from '../../api/types';
import { Avatar } from '../../components/Avatar';

function balanceClass(netBalancePaise: number): string {
  if (netBalancePaise > 0) return 'amount-positive';
  if (netBalancePaise < 0) return 'amount-negative';
  return 'amount-zero';
}

export function BalancesTab({ groupId, me }: { groupId: number; me?: User }) {
  const balances = useBalances(groupId);
  const simplify = useSimplify(groupId);
  const createSettlement = useCreateSettlement(groupId);
  const settlements = useSettlements(groupId);

  // A payment you already recorded to someone but they haven't confirmed yet.
  const hasPendingTo = (toUserId: number) =>
    settlements.data?.some(
      (x) => x.status === 'PENDING' && x.fromUserId === me?.id && x.toUserId === toUserId,
    ) ?? false;

  return (
    <div>
      <div className="card">
        <h3>Who owes what</h3>
        {balances.isLoading && <p className="muted">Loading…</p>}
        {balances.data?.map((b) => (
          <div key={b.userId} className="list-item">
            <span className="row-main">
              <Avatar id={b.userId} name={b.name} />
              <span className="title">{b.userId === me?.id ? 'You' : b.name}</span>
            </span>
            <span className={balanceClass(b.netBalancePaise)}>
              {b.netBalancePaise === 0
                ? 'settled up'
                : b.netBalancePaise > 0
                  ? `is owed ${paiseToRupeeString(b.netBalancePaise)}`
                  : `owes ${paiseToRupeeString(-b.netBalancePaise)}`}
            </span>
          </div>
        ))}
      </div>

      <div className="card">
        <h3>Suggested payments</h3>
        <p className="muted" style={{ marginTop: -6 }}>
          The fewest payments that would settle everyone up.
        </p>
        {simplify.isLoading && <p className="muted">Loading…</p>}
        {simplify.data && simplify.data.payments.length === 0 && (
          <p className="muted">Everyone is settled up. Nice! 🎉</p>
        )}
        {simplify.data?.payments.map((p, i) => (
          <div key={i} className="list-item" style={{ flexWrap: 'wrap' }}>
            <span className="row-main">
              <Avatar id={p.fromUserId} name={p.fromName} size={32} />
              <span>
                {p.fromUserId === me?.id ? 'You' : p.fromName} → {p.toUserId === me?.id ? 'you' : p.toName}
              </span>
            </span>
            <span style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <span className="amount">{paiseToRupeeString(p.amountPaise)}</span>
              {p.fromUserId === me?.id &&
                (hasPendingTo(p.toUserId) ? (
                  <span className="muted">Waiting for {p.toName} to confirm</span>
                ) : (
                  <button
                    className="link-button"
                    disabled={createSettlement.isPending}
                    onClick={() =>
                      createSettlement.mutate({ toUserId: p.toUserId, amountPaise: p.amountPaise })
                    }
                  >
                    {createSettlement.isPending ? 'Saving…' : 'Record'}
                  </button>
                ))}
            </span>
          </div>
        ))}
      </div>
    </div>
  );
}
