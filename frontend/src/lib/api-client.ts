import { apiRequest } from "@/services/http";
export { ApiError } from "@/services/http";
export function apiClient<T>(endpoint: string, options: RequestInit = {}): Promise<T> {
  return apiRequest<T>(endpoint.replace(/^\/api(?=\/)/, ""), options);
}
