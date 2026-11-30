import { apiRequest } from "@/services/http";

export type RefundBankAccount = { bankName: string; accountNumber: string; accountHolder: string; updatedAt: string | null };
export type RefundSummary = {
  id: number | string; amount: string; status: string; reason: string; reference: string | null;
  bankAccount: RefundBankAccount | null; bankAccountProvided: boolean; version: number;
};
export type RefundBankInput = { bankName: string; accountNumber: string; accountHolder: string; version: number };

export const refundApi = {
  saveBankAccount: (id: string | number, input: RefundBankInput) => apiRequest<RefundSummary>(`/me/refunds/${id}/bank-account`, {
    method: "PATCH", body: JSON.stringify({ bankName: input.bankName.trim(), accountNumber: input.accountNumber.replace(/\s/g, ""), accountHolder: input.accountHolder.trim(), version: input.version }),
  }),
};
