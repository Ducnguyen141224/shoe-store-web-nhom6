export type PaymentMethod = "COD" | "BANK_QR";

export type PaymentStatus =
  | "UNPAID"
  | "PAID"
  | "CANCELLED"
  | "REFUND_PENDING"
  | "REFUNDED";

export type RefundStatus = "PENDING" | "COMPLETED" | "REJECTED";

export type Payment = {
  id: number;
  orderId: number;
  method: PaymentMethod;
  amount: number;
  currency: string;
  status: PaymentStatus;
  paymentRevision: number;
  reference?: string;
  dueAt?: string;
  confirmedBy?: number;
  confirmedAt?: string;
  createdAt: string;
  updatedAt?: string;
  version: number;
};

export type CreatePaymentPayload = {
  orderId: number;
  amount: number;
  currency?: string;
  method: PaymentMethod;
  reference?: string;
  dueAt?: string;
  note?: string;
};

export type ConfirmPaymentPayload = {
  amount: string | number;
  version: number;
  expectedReference: string;
  reference: string;
  confirmedBy?: number;
  note?: string;
};

export type QrPaymentInfo = {
  orderCode: string;
  amount: number;
  bankName: string;
  bankBin: string;
  accountNumber: string;
  accountHolder: string;
  transferContent: string;
  qrImageUrl: string;
  note?: string;
};

export type CreateRefundPayload = {
  paymentId: number;
  operationKey: string;
  amount: number;
  reason?: string;
  reference?: string;
  confirmedBy?: number;
};

export type Refund = {
  id: number;
  paymentId: number;
  operationKey: string;
  amount: number;
  status: RefundStatus;
  reason?: string;
  reference?: string;
  confirmedBy?: number;
  confirmedAt?: string;
  createdAt: string;
};
