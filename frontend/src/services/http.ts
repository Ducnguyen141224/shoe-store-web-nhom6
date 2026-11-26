type ApiProblem = {
  title?: string;
  detail?: string;
  message?: string;
  code?: string;
  fieldErrors?: Record<string, string>;
  validationErrors?: Record<string, string>;
};

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly fieldErrors: Record<string, string> = {},
  ) {
    super(message);
    this.name = "ApiError";
  }
}

export const AUTH_LOST_EVENT = "soleva:auth-lost";

const apiBaseUrl = (import.meta.env.VITE_API_URL || "/api/v1").replace(/\/$/, "");
let csrf: { headerName: string; token: string } | null = null;
let csrfPromise: Promise<{ headerName: string; token: string }> | null = null;

function url(path: string) {
  if (!apiBaseUrl) {
    throw new ApiError(0, "API_NOT_CONFIGURED", "Chưa cấu hình VITE_API_URL cho giao diện.");
  }
  return `${apiBaseUrl}${path}`;
}

export const apiResourceUrl = (path: string) => url(path);

async function parseProblem(response: Response): Promise<ApiError> {
  const contentType = response.headers.get("content-type") ?? "";
  let problem: ApiProblem = {};
  if (contentType.includes("json")) {
    try {
      problem = (await response.json()) as ApiProblem;
    } catch {
      // An invalid error body still carries the HTTP status.
    }
  }
  return new ApiError(
    response.status,
    problem.code ?? "HTTP_ERROR",
    problem.detail ?? problem.message ?? problem.title ?? `Yêu cầu không thành công (${response.status}).`,
    problem.fieldErrors ?? problem.validationErrors ?? {},
  );
}

export function clearCsrfToken() {
  csrf = null;
  csrfPromise = null;
}

export async function refreshCsrfToken() {
  if (!csrfPromise) {
    csrfPromise = (async () => {
      const response = await fetch(url("/auth/csrf"), { credentials: "include" });
      if (!response.ok) throw await parseProblem(response);
      const value = (await response.json()) as { headerName: string; token: string };
      csrf = value;
      return value;
    })().finally(() => {
      csrfPromise = null;
    });
  }
  return csrfPromise;
}

export async function apiRequest<T>(path: string, init: RequestInit = {}, options: { allowEmptyResponse?: boolean } = {}): Promise<T> {
  const method = (init.method ?? "GET").toUpperCase();
  const headers = new Headers(init.headers);
  if (init.body !== undefined && !(init.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  const mutating = !["GET", "HEAD", "OPTIONS"].includes(method);
  if (mutating) {
    const token = csrf ?? await refreshCsrfToken();
    headers.set(token.headerName, token.token);
  }

  let response: Response;
  try {
    response = await fetch(url(path), { ...init, method, headers, credentials: "include" });
    if (response.status === 403 && mutating) {
      clearCsrfToken();
      const refreshed = await refreshCsrfToken();
      headers.set(refreshed.headerName, refreshed.token);
      response = await fetch(url(path), { ...init, method, headers, credentials: "include" });
    }
  } catch {
    throw new ApiError(0, "NETWORK_ERROR", "Không kết nối được máy chủ. Vui lòng thử lại.");
  }
  if (!response.ok) {
    const problem = await parseProblem(response);
    if (response.status === 401 && path !== "/auth/login") {
      window.dispatchEvent(new Event(AUTH_LOST_EVENT));
    }
    throw problem;
  }
  if (response.status === 204) return undefined as T;
  const body = await response.text();
  if (!body.trim()) {
    if (options.allowEmptyResponse) return undefined as T;
    throw new ApiError(response.status, "EMPTY_RESPONSE", "Máy chủ trả về phản hồi rỗng. Vui lòng tải lại hoặc thử lại yêu cầu.");
  }
  try {
    return JSON.parse(body) as T;
  } catch {
    throw new ApiError(response.status, "INVALID_RESPONSE", "Phản hồi từ máy chủ không đúng định dạng. Vui lòng thử lại.");
  }
}

export function apiAsset(path: string | null | undefined): string | undefined {
  if (!path) return undefined;
  return new URL(path, new URL(apiBaseUrl, window.location.origin)).href;
}
