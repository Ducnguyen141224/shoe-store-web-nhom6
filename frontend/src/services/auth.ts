import { ApiError, apiRequest, clearCsrfToken } from "@/services/http";
import type { AuthUser, LoginRequest, ProfileUpdateRequest, RegisterRequest } from "@/types/auth";

export async function getCurrentUser(): Promise<AuthUser | null> {
  try {
    return await apiRequest<AuthUser>("/auth/me");
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return null;
    throw error;
  }
}

export async function login(request: LoginRequest): Promise<AuthUser> {
  const user = await apiRequest<AuthUser>("/auth/login", {
    method: "POST",
    body: JSON.stringify(request),
  });
  clearCsrfToken();
  return user;
}

export async function registerAccount(request: RegisterRequest): Promise<void> {
  await apiRequest<void>("/auth/register", {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export async function verifyRegistration(email: string, code: string): Promise<AuthUser> {
  const user = await apiRequest<AuthUser>("/auth/register/verify", {
    method: "POST", body: JSON.stringify({ email, code }),
  });
  clearCsrfToken();
  return user;
}

export function resendRegistrationCode(email: string): Promise<{ message: string }> {
  return apiRequest("/auth/register/resend", {
    method: "POST", body: JSON.stringify({ email }),
  });
}

export type SocialProvider = { id: "google"; name: string; authorizationUrl: string };

export async function getSocialProviders(): Promise<SocialProvider[]> {
  const data = await apiRequest<{ providers: SocialProvider[] }>("/auth/social-providers");
  return data.providers.filter((provider) => provider.id === "google");
}

export async function getSocialLinks(): Promise<string[]> {
  const data = await apiRequest<{ providers: string[] }>("/me/social-links");
  return data.providers;
}

export async function beginSocialLink(provider: SocialProvider["id"]): Promise<string> {
  const data = await apiRequest<{ authorizationUrl: string }>(`/me/social-links/${provider}`, {
    method: "POST",
  });
  return data.authorizationUrl;
}

export async function logout(): Promise<void> {
  try {
    await apiRequest<void>("/auth/logout", { method: "POST" });
  } finally {
    clearCsrfToken();
  }
}

export function updateProfile(request: ProfileUpdateRequest): Promise<AuthUser> {
  return apiRequest<AuthUser>("/me", {
    method: "PATCH",
    body: JSON.stringify(request),
  });
}

export function changePassword(request: {
  currentPassword: string; newPassword: string; confirmPassword: string;
}): Promise<void> {
  return apiRequest<void>("/me/password", { method: "POST", body: JSON.stringify(request) });
}

export function requestPasswordReset(email: string): Promise<{ message: string }> {
  return apiRequest("/auth/forgot-password", {
    method: "POST", body: JSON.stringify({ email }),
  });
}

export function resetPassword(token: string, password: string,
                              confirmPassword: string): Promise<{ message: string }> {
  return apiRequest("/auth/reset-password", {
    method: "POST", body: JSON.stringify({ token, password, confirmPassword }),
  });
}

export function acceptInvitation(token: string, password: string,
                                 confirmPassword: string): Promise<{ message: string }> {
  return apiRequest("/auth/accept-invitation", {
    method: "POST", body: JSON.stringify({ token, password, confirmPassword }),
  });
}

export function requestEmailChange(newEmail: string): Promise<{ message: string }> {
  return apiRequest("/me/email-change", {
    method: "POST", body: JSON.stringify({ newEmail }),
  });
}

export function confirmEmailChange(token: string): Promise<{ message: string }> {
  return apiRequest("/me/email-change/confirm", {
    method: "POST", body: JSON.stringify({ token }),
  });
}
