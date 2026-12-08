import { Alert } from "@/components/ui/alert";
import { ApiError } from "@/lib/api-error";

export function isPlanLimitError(error: unknown): error is ApiError {
  return error instanceof ApiError && error.code === "PLAN_LIMIT_REACHED";
}

export function PlanLimitNotice({ error }: { error: ApiError }) {
  return (
    <Alert tone="danger">
      <p className="font-semibold">Đã đạt giới hạn gói</p>
      <p className="mt-1">Lưu trữ bớt học viên hoặc liên hệ nâng cấp để tiếp tục.</p>
      {error.traceId ? <p className="mt-1 text-xs">Mã hỗ trợ: <code className="font-mono">{error.traceId}</code></p> : null}
    </Alert>
  );
}
