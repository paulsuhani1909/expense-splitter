import { Icon } from '../components/Icon';
import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useBalances, useGroup } from '../api/hooks';
import { paiseToRupeeString } from '../api/money';
import { Avatar } from '../components/Avatar';
import { useAuth } from '../auth/AuthContext';
import { AddMemberForm } from './group/AddMemberForm';
import { ExpensesTab } from './group/ExpensesTab';
import { BalancesTab } from './group/BalancesTab';
import { SettleTab } from './group/SettleTab';
import { InsightsTab } from './group/InsightsTab';

type Tab = 'expenses' | 'balances' | 'settle' | 'insights';

export function GroupPage() {
  const { groupId: groupIdParam } = useParams();
  const groupId = Number(groupIdParam);
  const { user } = useAuth();
  const group = useGroup(groupId);
  const balances = useBalances(groupId);
  const myNet = balances.data?.find((b) => b.userId === user?.id)?.netBalancePaise;
  const [tab, setTab] = useState<Tab>('expenses');

  return (
    <>
      <header className="topbar">
        <Link to="/" className="link-button">
          ‹ Groups
        </Link>
        <h1>{group.data?.name ?? 'Loading…'}</h1>
        <span style={{ width: 50 }} />
      </header>

      <main className="page">
        {group.isLoading && <p className="muted">Loading…</p>}
        {group.isError && <p className="error-text">Could not load this group.</p>}

        {group.data && (
          <>
            <div className="hero">
              <div className="hero-label">
                {myNet === undefined ? 'Your balance' : myNet > 0 ? "You're owed" : myNet < 0 ? 'You owe' : 'Your balance'}
              </div>
              <div className="hero-amount">
                {myNet === undefined
                  ? '…'
                  : myNet === 0
                    ? 'All settled up'
                    : paiseToRupeeString(Math.abs(myNet))}
              </div>
              <div className="avatar-stack">
                {group.data.members.map((m) => (
                  <Avatar key={m.userId} id={m.userId} name={m.name} size={32} />
                ))}
              </div>
            </div>

            <div className="card">
              {group.data.members.map((m) => (
                <div key={m.userId} className="list-item">
                  <div className="row-main">
                    <Avatar id={m.userId} name={m.name} />
                    <span>
                      {m.userId === user?.id ? 'You' : m.name}
                      {m.role === 'ADMIN' && <span className="badge" style={{ marginLeft: 8 }}>admin</span>}
                    </span>
                  </div>
                  <span className="muted">{m.email}</span>
                </div>
              ))}
              <AddMemberForm groupId={groupId} />
            </div>

            {tab === 'expenses' && <ExpensesTab groupId={groupId} group={group.data} me={user} />}
            {tab === 'balances' && <BalancesTab groupId={groupId} me={user} />}
            {tab === 'settle' && <SettleTab groupId={groupId} group={group.data} me={user} />}
            {tab === 'insights' && <InsightsTab groupId={groupId} group={group.data} me={user} />}

            <div className="tabs">
              <button className={`tab ${tab === 'expenses' ? 'active' : ''}`} onClick={() => setTab('expenses')} >
                <span className="tab-icon"><Icon name="receipt" /></span>
                Expenses
              </button>
              <button className={`tab ${tab === 'balances' ? 'active' : ''}`} onClick={() => setTab('balances')}>
                <span className="tab-icon"><Icon name="scale" /></span>
                Balances
              </button>
              <button className={`tab ${tab === 'settle' ? 'active' : ''}`} onClick={() => setTab('settle')}>
                <span className="tab-icon"><Icon name="swap" /></span>
                Settle up
              </button>
              <button className={`tab ${tab === 'insights' ? 'active' : ''}`} onClick={() => setTab('insights')}>
                <span className="tab-icon"><Icon name="chart" /></span>
                Insights
              </button>
            </div>
          </>
        )}
      </main>
    </>
  );
}
