import type { AccountStatus, CustomerGroup } from "@/types/auth";

export type Customer = {
  id: string;
  fullName: string;
  email: string;
  phone: string | null;
  address: string | null;
  dateOfBirth: string | null;
  status: AccountStatus;
  customerGroup: CustomerGroup;
  createdAt: string;
  orderCount: number;
  totalSpent: string;
  version: number;
};

export type PageResponse<T> = {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

export type InviteCustomerRequest = {
  fullName: string;
  email: string;
  phone?: string;
  address?: string;
  dateOfBirth?: string;
  customerGroup: CustomerGroup;
};
