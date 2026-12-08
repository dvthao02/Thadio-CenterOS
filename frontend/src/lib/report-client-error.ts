import { apiRequest } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";

const MAX_PER_PAGE_LOAD = 5;
const reported = new Set<string>();

/**
 * Gửi lỗi giao diện về máy chủ cho Developer Console. Lỗi API không gửi vì máy chủ đã tự ghi.
 * Không bao giờ ném lỗi: việc báo lỗi không được làm hỏng thêm trang đang lỗi.
 */
export function reportClientError(reason: unknown): void {
  if (reason instanceof ApiError || typeof window === "undefined") return;
  const error = reason instanceof Error ? reason : new Error(String(reason));
  const message = (error.message || error.name).slice(0, 2000);
  const key = `${error.name}:${message}`;
  if (reported.has(key) || reported.size >= MAX_PER_PAGE_LOAD) return;
  reported.add(key);
  void apiRequest("/api/v1/client-errors", {
    method: "POST",
    body: {
      type: error.name.slice(0, 200),
      message,
      stack: error.stack?.slice(0, 12000),
      // Chỉ đường dẫn: query có thể chứa token hoặc từ khóa là dữ liệu cá nhân.
      path: window.location.pathname.slice(0, 300),
    },
  }).catch(() => undefined);
}

export function resetReportedClientErrors(): void {
  reported.clear();
}
