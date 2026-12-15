import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiBlob, apiFetch } from './client';
import { setTokens } from './tokenStore';
import type {
  AuthResponse,
  BalanceView,
  ExpenseView,
  GroupSummary,
  Frequency,
  GroupView,
  MonthlySummary,
  PageView,
  RecurringView,
  SettlementView,
  SimplifyResult,
  SplitType,
  UpiLinkView,
  User,
} from './types';

function newIdempotencyKey(): string {
  return crypto.randomUUID();
}

// ---- Auth ----

export function useSignup() {
  return useMutation({
    mutationFn: (body: { name: string; email: string; password: string }) =>
      apiFetch<AuthResponse>('/auth/signup', { method: 'POST', body }),
    onSuccess: (data) => setTokens({ accessToken: data.accessToken, refreshToken: data.refreshToken }),
  });
}

export function useLogin() {
  return useMutation({
    mutationFn: (body: { email: string; password: string }) =>
      apiFetch<AuthResponse>('/auth/login', { method: 'POST', body }),
    onSuccess: (data) => setTokens({ accessToken: data.accessToken, refreshToken: data.refreshToken }),
  });
}

export function useMe(enabled: boolean) {
  return useQuery({
    queryKey: ['me'],
    queryFn: () => apiFetch<User>('/users/me'),
    enabled,
    staleTime: 60_000,
  });
}

export function useUpdateProfile() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: { name?: string; upiId?: string; emailReminders?: boolean }) =>
      apiFetch<User>('/users/me', { method: 'PATCH', body }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['me'] }),
  });
}

// ---- Groups ----

export function useGroups(enabled: boolean) {
  return useQuery({
    queryKey: ['groups'],
    queryFn: () => apiFetch<GroupSummary[]>('/groups'),
    enabled,
  });
}

export function useGroup(groupId: number) {
  return useQuery({
    queryKey: ['groups', groupId],
    queryFn: () => apiFetch<GroupView>(`/groups/${groupId}`),
  });
}

export function useCreateGroup() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: { name: string }) => apiFetch<GroupView>('/groups', { method: 'POST', body }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['groups'] }),
  });
}

export function useAddMember(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: { email: string }) =>
      apiFetch<GroupView>(`/groups/${groupId}/members`, { method: 'POST', body }),
    onSuccess: (data) => {
      qc.setQueryData(['groups', groupId], data);
      qc.invalidateQueries({ queryKey: ['groups'] });
    },
  });
}

export function useRemoveMember(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (memberUserId: number) =>
      apiFetch<void>(`/groups/${groupId}/members/${memberUserId}`, { method: 'DELETE' }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['groups', groupId] });
      qc.invalidateQueries({ queryKey: ['groups'] });
    },
  });
}

// ---- Expenses ----

export function useExpenses(groupId: number, page: number) {
  return useQuery({
    queryKey: ['groups', groupId, 'expenses', page],
    queryFn: () => apiFetch<PageView<ExpenseView>>(`/groups/${groupId}/expenses?page=${page}&size=20`),
  });
}

export interface CreateExpenseInput {
  amountPaise: number;
  description: string;
  splitType: SplitType;
  expenseDate: string;
  paidBy?: number;
  participantUserIds?: number[];
  exactShares?: { userId: number; amountPaise: number }[];
  percentageShares?: { userId: number; percentage: number }[];
}

export function useCreateExpense(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateExpenseInput) =>
      apiFetch<ExpenseView>(`/groups/${groupId}/expenses`, {
        method: 'POST',
        body,
        idempotencyKey: newIdempotencyKey(),
      }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'expenses'] });
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'balances'] });
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'simplify'] });
    },
  });
}

export function useDeleteExpense(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (expenseId: number) => apiFetch<void>(`/expenses/${expenseId}`, { method: 'DELETE' }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'expenses'] });
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'balances'] });
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'simplify'] });
    },
  });
}

// ---- Balances & simplification ----

export function useBalances(groupId: number) {
  return useQuery({
    queryKey: ['groups', groupId, 'balances'],
    queryFn: () => apiFetch<BalanceView[]>(`/groups/${groupId}/balances`),
  });
}

export function useSimplify(groupId: number) {
  return useQuery({
    queryKey: ['groups', groupId, 'simplify'],
    queryFn: () => apiFetch<SimplifyResult>(`/groups/${groupId}/simplify`),
  });
}

// ---- Settlements ----

export function useSettlements(groupId: number) {
  return useQuery({
    queryKey: ['groups', groupId, 'settlements'],
    queryFn: () => apiFetch<SettlementView[]>(`/groups/${groupId}/settlements`),
  });
}

export function useCreateSettlement(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: { toUserId: number; amountPaise: number }) =>
      apiFetch<SettlementView>(`/groups/${groupId}/settlements`, {
        method: 'POST',
        body,
        idempotencyKey: newIdempotencyKey(),
      }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['groups', groupId, 'settlements'] }),
  });
}

export function useConfirmSettlement(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (settlementId: number) =>
      apiFetch<SettlementView>(`/settlements/${settlementId}/confirm`, { method: 'POST' }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'settlements'] });
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'balances'] });
      qc.invalidateQueries({ queryKey: ['groups', groupId, 'simplify'] });
    },
  });
}

export function useUpiLink() {
  return useMutation({
    mutationFn: (settlementId: number) =>
      apiFetch<UpiLinkView>(`/settlements/${settlementId}/upi-link`),
  });
}

// ---- Monthly summary ----

export function useSummary(groupId: number, month: string) {
  return useQuery({
    queryKey: ['groups', groupId, 'summary', month],
    queryFn: () => apiFetch<MonthlySummary>(`/groups/${groupId}/summary?month=${month}`),
  });
}

// ---- Repeating expenses ----

export function useRecurring(groupId: number) {
  return useQuery({
    queryKey: ['groups', groupId, 'recurring'],
    queryFn: () => apiFetch<RecurringView[]>(`/groups/${groupId}/recurring`),
  });
}

export interface CreateRecurringInput extends Omit<CreateExpenseInput, 'expenseDate'> {
  frequency: Frequency;
  startDate: string;
}

export function useCreateRecurring(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateRecurringInput) =>
      apiFetch<RecurringView>(`/groups/${groupId}/recurring`, { method: 'POST', body }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['groups', groupId] });
    },
  });
}

export function useStopRecurring(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (ruleId: number) => apiFetch<void>(`/recurring/${ruleId}`, { method: 'DELETE' }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['groups', groupId, 'recurring'] }),
  });
}

// ---- Receipts ----

export function useAttachReceipt(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ expenseId, file }: { expenseId: number; file: File }) => {
      const form = new FormData();
      form.append('file', file);
      return apiFetch<unknown>(`/expenses/${expenseId}/receipt`, { method: 'POST', body: form });
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['groups', groupId, 'expenses'] }),
  });
}

export function useRemoveReceipt(groupId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (expenseId: number) => apiFetch<void>(`/expenses/${expenseId}/receipt`, { method: 'DELETE' }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['groups', groupId, 'expenses'] }),
  });
}

/** Opens a receipt in a new tab. The tab is opened straight away (inside the click) so popup blockers allow it. */
export async function openReceipt(expenseId: number): Promise<void> {
  const tab = window.open('', '_blank');
  try {
    const blob = await apiBlob(`/expenses/${expenseId}/receipt`);
    const url = URL.createObjectURL(blob);
    if (tab) tab.location.href = url;
    else window.location.href = url;
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
  } catch (e) {
    tab?.close();
    throw e;
  }
}

// ---- CSV export ----

export async function downloadCsv(groupId: number, kind: 'expenses' | 'settlements', fileName: string): Promise<void> {
  const blob = await apiBlob(`/groups/${groupId}/export/${kind}.csv`);
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
}
