export type PaymentMethod = "COD" | "VIETQR_BANK_TRANSFER";

export type PaymentStatus =
  | "PENDING"
  | "COMPLETED"
  | "FAILED"
  | "CANCELLED"
  | "REFUND_PENDING"
  | "REFUNDED";

export type RefundStatus = "PENDING" | "COMPLETED" | "REJECTED";

export type Payment = {
  id: number;
  orderId: number;
  orderCode: string;
  amount: number;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
  transactionReference?: string;
  paidAt?: string;
  note?: string;
  confirmedBy?: string;
  createdAt: string;
  updatedAt?: string;
};

export type CreatePaymentPayload = {
  orderId: number;
  orderCode: string;
  amount: number;
  paymentMethod: PaymentMethod;
  note?: string;
};

export type ConfirmPaymentPayload = {
  transactionReference: string;
  note?: string;
  confirmedBy?: string;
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
  orderId: number;
  amount: number;
  reason: string;
  proofImageUrl?: string;
};

export type Refund = {
  id: number;
  paymentId: number;
  orderId: number;
  orderCode: string;
  amount: number;
  reason?: string;
  proofImageUrl?: string;
  status: RefundStatus;
  processedBy?: string;
  createdAt: string;
  completedAt?: string;
};
