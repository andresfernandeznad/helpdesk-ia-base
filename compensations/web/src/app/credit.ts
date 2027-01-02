export interface Credit {
  id: number;
  customer: string;
  month: string;
  amountCents: number;
  status: 'PENDING' | 'APPROVED';
}

export interface MonthOfCredits {
  month: string;
  items: Credit[];
}
