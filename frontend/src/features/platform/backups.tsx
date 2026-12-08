"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { listBackups, requestBackup } from "@/services/backup-service";
import { PLATFORM_BACKUP_MANAGE, PLATFORM_BACKUP_READ } from "@/types/auth";
import type { BackupOverview, BackupRun } from "@/types/backup";

import { usePlatformPermission } from "./platform-access";

const STATUS: Record<BackupRun["status"], { label: string; tone: BadgeTone }> = {
  REQUESTED: { label: "Đang chờ", tone: "info" },
  RUNNING: { label: "Đang sao lưu", tone: "info" },
  SUCCEEDED: { label: "Thành công", tone: "success" },
  FAILED: { label: "Thất bại", tone: "danger" },
};

const ERRORS: Record<NonNullable<BackupRun["errorCode"]>, string> = {
  NOT_CONFIGURED: "Máy chủ chưa đặt thư mục sao lưu (CLASSOS_BACKUP_DIR)",
  DUMP_FAILED: "pg_dump lỗi, xem log của worker",
  TIMEOUT: "Chạy quá thời gian cho phép",
  INTERRUPTED: "Worker dừng giữa chừng",
};

function formatSize(bytes: number): string {
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / (1024 * 1024)).toLocaleString("vi-VN", { maximumFractionDigits: 1 })} MB`;
}

export function Backups() {
  const canManage = usePlatformPermission(PLATFORM_BACKUP_READ);
  const canRequest = usePlatformPermission(PLATFORM_BACKUP_MANAGE);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<BackupOverview>();
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  const load = useCallback(async () => {
    try {
      setResult(await listBackups(page));
      setError(undefined);
    } catch (failure) {
      setError(failure);
    }
  }, [page]);

  const isOpen = result?.items.some((run) => run.status === "REQUESTED" || run.status === "RUNNING") ?? false;

  useEffect(() => {
    if (!canManage) return;
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canManage, load]);

  useEffect(() => {
    if (!canManage || !isOpen) return;
    // Đang chờ worker thì tự tải lại, khỏi phải bấm F5.
    const timer = setInterval(() => void load(), 5000);
    return () => clearInterval(timer);
  }, [canManage, isOpen, load]);

  async function backUp() {
    setIsSubmitting(true);
    setError(undefined);
    try {
      await requestBackup();
      setPage(0);
      await load();
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (!canManage) return <Alert>Tài khoản không có quyền sao lưu.</Alert>;

  return (
    <div>
      <PageHeader
        title="Backup"
        meta={result?.lastSuccessAt ? `Thành công gần nhất ${formatDateTime(result.lastSuccessAt)}` : undefined}
        actions={canRequest && <Button size="sm" disabled={isSubmitting || isOpen || !result} onClick={() => void backUp()}>{isSubmitting ? "Đang gửi…" : "Sao lưu ngay"}</Button>}
      />

      <Alert>
        Tệp nằm trên máy chủ, không tải về hay khôi phục từ web được. Sao lưu từ đây chưa gồm tài khoản database, chưa mã hóa và không tự xóa bản cũ.
        Bản sao lưu chỉ đáng tin sau khi khôi phục thử đạt (chạy restore-check.ps1 trên máy chủ).
      </Alert>
      {result?.stale ? <Alert className="mt-3" tone="warning">Chưa có bản sao lưu thành công nào trong 24 giờ qua.</Alert> : null}
      {result && !result.workerAlive ? <Alert className="mt-3" tone="danger">Worker đang không chạy nên yêu cầu sao lưu sẽ nằm chờ.</Alert> : null}
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!result && !error ? <Spinner label="Đang tải lịch sử sao lưu" /> : null}
      {result?.items.length === 0 ? <Alert className="mt-3">Chưa có lần sao lưu nào được ghi lại.</Alert> : null}

      {result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table">
              <thead>
                <tr><th>Thời điểm</th><th>Nguồn</th><th>Trạng thái</th><th>Tệp</th><th>Khôi phục thử</th></tr>
              </thead>
              <tbody>
                {result.items.map((run) => (
                  <tr key={run.id}>
                    <td>{formatDateTime(run.requestedAt)}</td>
                    <td>{run.source === "WEB" ? (run.requestedByName ?? "Admin Portal") : "Script trên máy chủ"}</td>
                    <td>
                      <Badge tone={STATUS[run.status].tone}>{STATUS[run.status].label}</Badge>
                      {run.errorCode ? <span className="block text-muted">{ERRORS[run.errorCode]}</span> : null}
                    </td>
                    <td>
                      {run.fileName ? <code className="font-mono text-xs">{run.fileName}</code> : "—"}
                      {run.sizeBytes ? <span className="block text-muted">{formatSize(run.sizeBytes)}</span> : null}
                    </td>
                    <td>{run.restoreCheckedAt ? `Đạt ${formatDateTime(run.restoreCheckedAt)}` : run.status === "SUCCEEDED" ? <span className="text-muted">Chưa thử</span> : "—"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="mt-5 flex items-center justify-between">
            <Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
            <span className="text-sm text-muted">Trang {result.page + 1} · {result.totalItems} lần</span>
            <Button variant="secondary" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
          </div>
        </>
      ) : null}
    </div>
  );
}
