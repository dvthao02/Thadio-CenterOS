"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { Pager } from "@/components/ui/pager";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { getSchemaOverview } from "@/services/system-service";
import { PLATFORM_SYSTEM_READ } from "@/types/auth";
import type { SchemaOverview, SchemaState } from "@/types/system";

import { usePlatformPermission } from "./platform-access";
import { TenantDrawer } from "./tenant-drawer";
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
  const canView = usePlatformPermission(PLATFORM_SYSTEM_READ);
  const [overview, setOverview] = useState<SchemaOverview>();
  const [viewing, setViewing] = useState<{ id: string; name: string }>();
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
                <tr key={item.tenantId} className="ui-row-open" onClick={rowOpen(() => setViewing({ id: item.tenantId, name: item.tenantName }))}>
                  <td>
                    <DrawerLink className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`} onOpen={() => setViewing({ id: item.tenantId, name: item.tenantName })}>{item.tenantName}</DrawerLink>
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
        <Pager page={page} size={tenants.size} total={tenants.totalItems} unit="trung tâm" onPage={setPage} />
      ) : null}
      {viewing ? <TenantDrawer tenant={viewing} onClose={() => setViewing(undefined)} /> : null}
    </div>
  );
}
