import { apiRequest } from "@/services/http";
import type { Customer, InviteCustomerRequest, PageResponse } from "@/types/customer";
import type { AccountStatus } from "@/types/auth";

export function listCustomers(query: string, status: string, page = 0, size = 20) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (query.trim()) params.set("q", query.trim());
  if (status) params.set("status", status);
  return apiRequest<PageResponse<Customer>>(`/admin/customers?${params}`);
}

export function inviteCustomer(request: InviteCustomerRequest) {
  return apiRequest<Customer>("/admin/customers", {
    method: "POST", body: JSON.stringify(request),
  });
}

export function updateCustomer(customer: Customer, request: Partial<InviteCustomerRequest>) {
  return apiRequest<Customer>(`/admin/customers/${customer.id}`, {
    method: "PATCH",
    body: JSON.stringify({
      fullName: request.fullName ?? customer.fullName,
      phone: request.phone ?? customer.phone,
      address: request.address ?? customer.address,
      dateOfBirth: request.dateOfBirth ?? customer.dateOfBirth,
      customerGroup: request.customerGroup ?? customer.customerGroup,
      version: customer.version,
    }),
  });
}

export function setCustomerStatus(id: string, status: AccountStatus) {
  return apiRequest<Customer>(`/admin/customers/${id}/status`, {
    method: "PATCH", body: JSON.stringify({ status }),
  });
}

export function deleteCustomer(id: string) {
  return apiRequest<void>(`/admin/customers/${id}`, { method: "DELETE" });
}

export function sendCustomerPasswordReset(id: string) {
  return apiRequest<{ message: string }>(`/admin/customers/${id}/password-reset`, { method: "POST" });
}
