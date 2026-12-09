"use client";

import { useEffect } from "react";

import { reportClientError } from "@/lib/report-client-error";

import { ErrorNotice } from "./error-notice";
import { Button } from "./ui/button";
import { Card } from "./ui/card";

export function PortalError({ error, reset }: { error: Error & { digest?: string }; reset: () => void }) {
  useEffect(() => reportClientError(error), [error]);
  return (
    <Card className="mx-auto max-w-xl p-4">
      <h1 className="text-xl font-semibold">Không thể hiển thị trang</h1>
      <div className="mt-4">
        <ErrorNotice error={error} />
      </div>
      <Button className="mt-5" icon="refresh" onClick={reset}>
        Thử lại
      </Button>
    </Card>
  );
}
