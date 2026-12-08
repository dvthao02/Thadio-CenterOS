"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { getSchemaOverview } from "@/services/system-service";
import { PLATFORM_TENANT_READ } from "@/types/auth";
import type { SchemaOverview, SchemaState } from "@/types/system";

import { usePlatformPermission } from "./platform-access";
import { PROVISION_ERROR_LABELS, TENANT_STATUS_LABELS, statusTone } from "./tenant-presenter";

const STATE_LABELS: Record<SchemaState, string> = {
  CURRENT: "Đúng phiên bản",
  MISMATCH: "Lệch phiên bản",
  ERROR: "Cập nhật lỗi",
  UNKNOWN: "Chưa rõ",
};

const STATE_TONES: Record<SchemaState, BadgeTone> = {
  CURRENT: "success",
  MISMATCH: "warning",
  ERROR: "danger",
  UNKNOWN: "neutral",
};

export function DatabaseStatus() {
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const [overview, setOverview] = useState<SchemaOverview>();
  const [page, setPage] = useState(0);
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    if (!canView) return;
    getSchemaOverview(page).then((next) => { setOverview(next); setError(undefined); }).catch(setError);
  }, [canView, page]);

  if (!canView) return <Alert>Tài khoản không có quyền xem database.</Alert>;

  const tenants = overview?.tenants;

  return (
    <div>
      <PageHeader title="Database" meta={overview ? `Phiên bản hiện tại: ${overview.latestVersion}` : undefined} />
      {error ? <ErrorNotice error={error} /> : null}
      {!overview && !error ? <Spinner label="Đang tải phiên bản database" /> : null}

      {overview ? (
        <Alert className="mb-3" tone={overview.problemCount ? "warning" : "info"}>
          {overview.problemCount
            ? `${overview.problemCount} trung tâm cần cập nhật database. Người vận hành chạy cập nhật database trên máy chủ (migrate-tenants), rồi tải lại trang. Trung tâm đang tạm khóa chỉ mở lại được khi database đúng phiên bản.`
            : "Mọi trung tâm đang dùng đúng phiên bản."}
        </Alert>
      ) : null}

      {tenants?.items.length ? (
        <div className="ui-table-wrap">
          <table className="ui-table">
            <thead>
              <tr><th>Trung tâm</th><th>Hoạt động</th><th>Database</th><th>Phiên bản</th><th>Lỗi</th><th>Kiểm tra lúc</th></tr>
            </thead>
            <tbody>
              {tenants.items.map((item) => (
                <tr key={item.tenantId}>
                  <td>
                    <Link className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`}>{item.tenantName}</Link>
                    <span className="block text-muted">{item.slug}</span>
                  </td>
                  <td><Badge tone={statusTone(item.tenantStatus)}>{TENANT_STATUS_LABELS[item.tenantStatus]}</Badge></td>
                  <td><Badge tone={STATE_TONES[item.state]}>{STATE_LABELS[item.state]}</Badge></td>
                  <td>{item.version ?? ""}</td>
                  <td>{item.errorCode ? PROVISION_ERROR_LABELS[item.errorCode] : ""}</td>
                  <td>{item.checkedAt ? formatDateTime(item.checkedAt) : ""}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}

      {tenants && tenants.totalItems > tenants.size ? (
        <div className="mt-5 flex items-center justify-between">
          <Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
          <span className="text-sm text-muted">Trang {tenants.page + 1} · {tenants.totalItems} trung tâm</span>
          <Button variant="secondary" disabled={(page + 1) * tenants.size >= tenants.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
        </div>
      ) : null}
    </div>
  );
}
