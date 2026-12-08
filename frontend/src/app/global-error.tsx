"use client";

import { useEffect } from "react";

import { reportClientError } from "@/lib/report-client-error";

import "./globals.css";

/** Lỗi ngay ở layout gốc: Next thay cả trang bằng file này nên phải tự dựng html và body. */
export default function GlobalError({ error, reset }: { error: Error & { digest?: string }; reset: () => void }) {
  useEffect(() => reportClientError(error), [error]);
  return (
    <html lang="vi">
      <body>
        <main className="mx-auto max-w-xl p-6">
          <h1 className="text-xl font-semibold">Ứng dụng gặp lỗi</h1>
          <p className="mt-2">Vui lòng thử lại. Nếu vẫn lỗi, hãy báo cho bộ phận hỗ trợ{error.digest ? ` kèm mã ${error.digest}` : ""}.</p>
          <button type="button" className="ui-link mt-4 font-semibold" onClick={reset}>Thử lại</button>
        </main>
      </body>
    </html>
  );
}
