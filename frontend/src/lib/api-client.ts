import { ApiError } from "@/lib/api-error";
import type { ProblemDetails } from "@/types/api";

const CSRF_COOKIE_NAME = "XSRF-TOKEN";
const CSRF_HEADER_NAME = "X-XSRF-TOKEN";
const WRITE_METHODS = new Set(["POST", "PUT", "PATCH", "DELETE"]);
export const PLATFORM_MFA_REQUIRED_EVENT = "classos:platform-mfa-required";

export interface ApiRequestOptions extends Omit<RequestInit, "body"> {
  body?: unknown;
  bodyType?: "json" | "text";
}

function readCookie(name: string): string | undefined {
  if (typeof document === "undefined") {
    return undefined;
  }
  const prefix = `${encodeURIComponent(name)}=`;
  return document.cookie
    .split(";")
    .map((part) => part.trim())
    .find((part) => part.startsWith(prefix))
    ?.slice(prefix.length);
}

async function fetchCsrfToken(): Promise<string> {
  try {
    const response = await fetch("/api/v1/auth/csrf", {
      method: "GET",
      credentials: "include",
      headers: { Accept: "application/json" },
    });
    if (!response.ok) {
      throw await createApiError(response);
    }
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError({ message: "Network error", code: "NETWORK_ERROR", cause: error });
  }

  const token = readCookie(CSRF_COOKIE_NAME);
  if (!token) {
    throw new ApiError({ message: "Missing CSRF cookie", code: "CSRF_TOKEN_MISSING" });
  }
  return decodeURIComponent(token);
}

async function createApiError(response: Response): Promise<ApiError> {
  let problem: ProblemDetails | undefined;
  const contentType = response.headers.get("content-type") ?? "";
  if (contentType.includes("json")) {
    try {
      problem = (await response.json()) as ProblemDetails;
    } catch {
      problem = undefined;
    }
  }
  return new ApiError({
    message: problem?.detail ?? problem?.title ?? `HTTP ${response.status}`,
    status: response.status,
    code: problem?.code ?? `HTTP_${response.status}`,
    traceId: problem?.traceId ?? response.headers.get("X-Trace-Id") ?? undefined,
    problem,
  });
}

async function sendRequest(path: string, options: ApiRequestOptions = {}): Promise<Response> {
  const { body: requestBody, bodyType = "json", ...requestOptions } = options;
  const method = (requestOptions.method ?? "GET").toUpperCase();
  const headers = new Headers(options.headers);
  if (!headers.has("Accept")) headers.set("Accept", "application/json");

  if (WRITE_METHODS.has(method)) {
    headers.set(CSRF_HEADER_NAME, await fetchCsrfToken());
  }

  let body: BodyInit | undefined;
  if (requestBody !== undefined) {
    if (bodyType === "text") {
      if (typeof requestBody !== "string") {
        throw new TypeError("Text request body must be a string");
      }
      if (!headers.has("Content-Type")) headers.set("Content-Type", "text/plain; charset=UTF-8");
      body = requestBody;
    } else {
      if (!headers.has("Content-Type")) headers.set("Content-Type", "application/json");
      body = JSON.stringify(requestBody);
    }
  }

  let response: Response;
  try {
    response = await fetch(path, {
      ...requestOptions,
      method,
      headers,
      body,
      credentials: "include",
    });
  } catch (error) {
    throw new ApiError({ message: "Network error", code: "NETWORK_ERROR", cause: error });
  }

  if (!response.ok) {
    const error = await createApiError(response);
    const isPlatformRequest = path === "/api/v1/platform" || path.startsWith("/api/v1/platform/");
    if (isPlatformRequest && error.status === 403 && error.code === "MFA_ENROLLMENT_REQUIRED" && typeof window !== "undefined") {
      window.dispatchEvent(new CustomEvent(PLATFORM_MFA_REQUIRED_EVENT));
    }
    throw error;
  }
  return response;
}

export async function apiRequest<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  const response = await sendRequest(path, options);
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export async function apiRequestBlob(path: string, options: ApiRequestOptions = {}): Promise<Blob> {
  const response = await sendRequest(path, options);
  return response.blob();
}
