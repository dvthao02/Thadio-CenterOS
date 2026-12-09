"use client";

import { useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { IconButton } from "@/components/ui/button";
import { downloadBlob } from "@/lib/utils";

/** Tải CSV theo đúng bộ lọc đang xem. Máy chủ ghi nhật ký mỗi lần xuất. */
export function ExportButton({ fileName, load }: { fileName: string; load: () => Promise<Blob> }) {
  const [error, setError] = useState<unknown>();
  const [isBusy, setIsBusy] = useState(false);

  async function download() {
    setError(undefined);
    setIsBusy(true);
    try {
      downloadBlob(await load(), fileName);
    } catch (failure) {
      setError(failure);
    } finally {
      setIsBusy(false);
    }
  }

  return (
    <>
      <IconButton icon="download" label={isBusy ? "Đang xuất…" : "Xuất CSV"} variant="secondary" disabled={isBusy} onClick={() => void download()} />
      {error ? <ErrorNotice error={error} /> : null}
    </>
  );
}
