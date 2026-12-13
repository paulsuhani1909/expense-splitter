export interface User {
  id: number;
  name: string;
  email: string;
  upiId: string | null;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  expiresInSeconds: number;
  user: User;
}

export interface GroupSummary {
  id: number;
  name: string;
  currency: string;
  memberCount: number;
}

export interface MemberView {
  userId: number;
  name: string;
  email: string;
  role: 'ADMIN' | 'MEMBER';
}

export interface GroupView {
  id: number;
  name: string;
  currency: string;
  createdAt: string;
  members: MemberView[];
}

export type SplitType = 'EQUAL' | 'EXACT' | 'PERCENTAGE';

export interface SplitView {
  userId: number;
  shareAmountPaise: number;
}

export interface ExpenseView {
  id: number;
  groupId: number;
  paidBy: number;
  amountPaise: number;
  description: string;
  splitType: SplitType;
  expenseDate: string;
  createdAt: string;
  splits: SplitView[];
}

export interface PageView<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface BalanceView {
  userId: number;
  name: string;
  netBalancePaise: number;
}

export type SettlementStatus = 'PENDING' | 'CONFIRMED';

export interface SettlementView {
  id: number;
  groupId: number;
  fromUserId: number;
  toUserId: number;
  amountPaise: number;
  status: SettlementStatus;
  createdAt: string;
  settledAt: string | null;
}

export interface SimplifiedPaymentView {
  fromUserId: number;
  fromName: string;
  toUserId: number;
  toName: string;
  amountPaise: number;
}

export interface SimplifyResult {
  payments: SimplifiedPaymentView[];
}

export interface UpiLinkView {
  url: string;
}

export interface ApiErrorBody {
  timestamp: string;
  status: number;
  code: string;
  message: string;
  fieldErrors?: Record<string, string>;
}
