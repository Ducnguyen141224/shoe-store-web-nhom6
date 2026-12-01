export type UserRole = "CUSTOMER" | "ADMIN" | "STAFF";

export type AccountStatus = "INVITED" | "ACTIVE" | "LOCKED";

export type CustomerGroup = "NEW" | "REGULAR" | "VIP";

export type AuthUser = {
  id: string;
  fullName: string;
  email: string;
  phone: string | null;
  address: string | null;
  dateOfBirth: string | null;
  role: UserRole;
  status: AccountStatus;
  customerGroup: CustomerGroup;
  hasPassword: boolean;
  refundBankName?: string | null;
  refundAccountNumber?: string | null;
  refundAccountHolder?: string | null;
};

export type LoginRequest = { email: string; password: string };

export type RegisterRequest = LoginRequest & {
  fullName: string;
  phone: string;
  confirmPassword: string;
};

export type ProfileUpdateRequest = {
  fullName: string;
  phone: string;
  address: string;
  dateOfBirth?: string | null;
  refundBankName?: string | null;
  refundAccountNumber?: string | null;
  refundAccountHolder?: string | null;
};
