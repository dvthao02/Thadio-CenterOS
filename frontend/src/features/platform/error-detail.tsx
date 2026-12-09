"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { changeErrorStatus, getErrorDetail } from "@/services/diagnostics-service";
import { PLATFORM_DIAGNOSTICS_MANAGE, PLATFORM_DIAGNOSTICS_READ } from "@/types/auth";
import type { ErrorEventDetail, ErrorStatus } from "@/types/diagnostics";

import { buildErrorReport, ERROR_SOURCE, ERROR_STATUS } from "./error-presenter";
import { usePlatformPermission } from "./platform-access";

export function ErrorDetail({ id }: { id: string }) {
  const canView = usePlatformPermission(PLATFORM_DIAGNOSTICS_READ);
  const canTriage = usePlatformPermission(PLATFORM_DIAGNOSTICS_MANAGE);
  const [detail, setDetail] = useState<ErrorEventDetail>();
  const [error, setError] = useState<unknown>();
  const [report, setReport] = useState<string>();
  const [copied, setCopied] = useState(false);
  const [isSaving, setIsSaving] = useState(false);

  const load = useCallback(async () => {
    setError(undefined);
    try {
      setDetail(await getErrorDetail(id));
    } catch (failure) {
      setError(failure);
    }
  }, [id]);

  useEffect(() => {
    if (!canView) return;
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  async function setStatus(status: ErrorStatus) {
    setIsSaving(true);
    setError(undefined);
    try {
      setDetail(await changeErrorStatus(id, status));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSaving(false);
    }
  }

  async function copy(current: ErrorEventDetail) {
    const text = buildErrorReport(current);
    try {
      await navigator.clipboard.writeText(text);
      setCopied(true);
      setReport(undefined);
    } catch {
      // Trang không chạy qua HTTPS thì trình duyệt không cho chép: hiện sẵn để chọn và chép tay.
      setReport(text);
    }
  }

  if (!canView) return <Alert>Tài khoản không có quyền xem lỗi kỹ thuật.</Alert>;
  if (!detail) return error ? <ErrorNotice error={error} /> : <Spinner label="Đang tải chi tiết lỗi" />;

  const { item } = detail;
  return (
    <div>
      <PageHeader
        back={{ href: "/platform/errors", label: "Quay lại danh sách lỗi" }}
        title={item.errorType.split(".").pop() ?? item.errorType}
        meta={`${ERROR_SOURCE[item.source]} · ${item.occurrences} lần`}
        actions={<Button size="sm" icon={copied ? "done" : "copy"} onClick={() => void copy(detail)}>{copied ? "Đã chép" : "Sao chép báo cáo lỗi"}</Button>}
      />
      {error ? <ErrorNotice error={error} /> : null}
      {report ? (
        <Card className="mt-3 p-3">
          <label htmlFor="error-report" className="block text-sm font-semibold">Trình duyệt không cho chép tự động: chọn hết rồi chép</label>
          <textarea id="error-report" readOnly className="mt-1 h-48 w-full font-mono text-xs" value={report} onFocus={(event) => event.target.select()} />
        </Card>
      ) : null}

      <Card className="mt-3 p-4">
        <div className="flex flex-wrap items-center gap-2">
          <Badge tone={ERROR_STATUS[item.status].tone}>{ERROR_STATUS[item.status].label}</Badge>
          {item.severity === "FATAL" ? <Badge tone="danger">FATAL</Badge> : null}
          {(["RESOLVED", "IGNORED", "OPEN"] as ErrorStatus[]).filter((status) => canTriage && status !== item.status).map((status) => (
            <IconButton key={status} variant="secondary" disabled={isSaving} onClick={() => void setStatus(status)}
              icon={status === "RESOLVED" ? "done" : status === "IGNORED" ? "ban" : "refresh"}
              label={status === "RESOLVED" ? "Đánh dấu đã sửa" : status === "IGNORED" ? "Bỏ qua lỗi này" : "Mở lại"} />
          ))}
        </div>
        {detail.statusChangedAt ? <p className="mt-2 text-sm text-muted">Đổi trạng thái {formatDateTime(detail.statusChangedAt)}{detail.statusChangedByName ? ` bởi ${detail.statusChangedByName}` : ""}</p> : null}
        <p className="mt-3 break-words">{item.message}</p>
        <dl className="mt-3 grid gap-2 text-sm md:grid-cols-2">
          <div><dt className="text-muted">Kiểu lỗi</dt><dd className="font-mono break-all">{item.errorType}</dd></div>
          <div><dt className="text-muted">Vị trí trong mã</dt><dd className="font-mono break-all">{item.location}</dd></div>
          <div><dt className="text-muted">Phiên bản gần nhất</dt><dd>{item.appVersion}</dd></div>
          <div><dt className="text-muted">Xảy ra</dt><dd>từ {formatDateTime(item.firstSeenAt)} đến {formatDateTime(item.lastSeenAt)}</dd></div>
        </dl>
      </Card>

      {detail.stackTrace ? (
        <>
          <h2 className="mt-5">Chuỗi gọi hàm</h2>
          <Card className="mt-3 overflow-x-auto p-3"><pre className="text-xs">{detail.stackTrace}</pre></Card>
        </>
      ) : null}

      <h2 className="mt-5">Các lần gần nhất</h2>
      <div className="ui-table-wrap mt-3">
        <table className="ui-table">
          <thead><tr><th>Lúc</th><th>Request</th><th>Mã hỗ trợ</th><th>Trung tâm</th><th>Tài khoản</th></tr></thead>
          <tbody>
            {detail.recent.map((occurrence, index) => (
              <tr key={`${occurrence.occurredAt}-${index}`}>
                <td>{formatDateTime(occurrence.occurredAt)}</td>
                <td className="font-mono text-xs break-all">{[occurrence.requestMethod, occurrence.requestPath].filter(Boolean).join(" ")}</td>
                <td className="font-mono text-xs break-all">{occurrence.traceId}</td>
                <td>{occurrence.tenantId ? <Link className="ui-link" href={`/platform/tenants/${occurrence.tenantId}`}>{occurrence.tenantName ?? "Mở"}</Link> : null}</td>
                <td>{occurrence.userId ? <Link className="ui-link" href={`/platform/accounts/${occurrence.userId}`}>Mở</Link> : null}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
