import { getFriendlyErrorMessage } from "@/lib/api-error";
import { ApiError } from "@/lib/api-error";

import { Alert } from "./ui/alert";

export function ErrorNotice({ error }: { error: unknown }) {
  return (
    <Alert tone="danger">
      <p className="font-semibold">{getFriendlyErrorMessage(error)}</p>
      {error instanceof ApiError && error.traceId ? (
        <p className="mt-1 text-xs">
          Mã hỗ trợ: <code className="font-mono">{error.traceId}</code>
        </p>
      ) : null}
    </Alert>
  );
}
