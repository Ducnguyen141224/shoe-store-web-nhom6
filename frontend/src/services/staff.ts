import { apiRequest } from "@/services/http";
import { json, type Page } from "@/services/catalog";
export type Staff = { id: string; fullName: string; email: string; phone: string | null; status: "ACTIVE" | "LOCKED"; version: number; createdAt: string };
export type StaffInput = { fullName: string; email: string; phone: string; password: string; status: "ACTIVE" | "LOCKED" };
export const staffApi = {
  list: (q: string, status: string, page: number) => apiRequest<Page<Staff>>("/admin/staff?" + new URLSearchParams({ q, status, page: String(page), size: "20" })),
  create: (input: StaffInput) => json<Staff>("/admin/staff", { fullName: input.fullName, email: input.email, phone: input.phone, password: input.password }),
  update: (staff: Staff, input: StaffInput) => json<Staff>("/admin/staff/" + staff.id, { fullName: input.fullName, phone: input.phone, status: input.status, version: staff.version }, "PATCH"),
  password: (staff: Staff, password: string) => json<Staff>("/admin/staff/" + staff.id + "/password", { password, version: staff.version }),
  remove: (staff: Staff) => apiRequest<void>(`/admin/staff/${staff.id}?version=${staff.version}`, { method: "DELETE" }),
};
