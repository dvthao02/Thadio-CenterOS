"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
import { formatDate, formatDateTime, formatPhone } from "@/lib/utils";
import { getCustomerHealth } from "@/services/care-service";
import { PLATFORM_TENANT_READ } from "@/types/auth";
import type { CustomerStage, Customers } from "@/types/care";

import { usePlatformPermission } from "./platform-access";
import { TenantDrawer } from "./tenant-drawer";

const STAGES: Record<CustomerStage, { label: string; next: string; tone: BadgeTone }> = {
  UNREADABLE: { label: "Không đọc được dữ liệu", next: "Xem System Health và Developer Console", tone: "danger" },
  NOT_SIGNED_IN: { label: "Chưa đăng nhập", next: "Gửi lại link đặt mật khẩu, hướng dẫn vào lần đầu", tone: "danger" },
  NO_DATA: { label: "Chưa nhập lớp, học viên", next: "Hỗ trợ tạo lớp và nhập danh sách", tone: "warning" },
  DORMANT: { label: "Bỏ dùng hơn 14 ngày", next: "Gọi hỏi lý do ngừng", tone: "danger" },
  NO_ATTENDANCE: { label: "Chưa điểm danh 30 ngày", next: "Hướng dẫn lập lịch và điểm danh", tone: "warning" },
  NO_INVOICE: { label: "Chưa thu phí qua ClassOS", next: "Hướng dẫn lập và phát hành hóa đơn", tone: "info" },
  HEALTHY: { label: "Đang dùng tốt", next: "", tone: "success" },
};

type Filter = "ATTENTION" | "HEALTHY" | "ALL";

const count = (value: number | null) => (value === null ? "—" : value);

/** Chỉ con số tổng và liên hệ của trung tâm; không có đường nào từ đây vào hồ sơ học viên. */
export function CustomerHealth() {
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const [result, setResult] = useState<Customers>();
  const [viewing, setViewing] = useState<{ id: string; name: string }>();
  const [error, setError] = useState<unknown>();
  const [filter, setFilter] = useState<Filter>("ATTENTION");

  useEffect(() => {
    if (!canView) return;
    getCustomerHealth().then(setResult).catch(setError);
  }, [canView]);

  if (!canView) return <Alert>Tài khoản không có quyền xem trung tâm.</Alert>;

  const all = result?.items ?? [];
  const healthy = all.filter((item) => item.stage === "HEALTHY");
  const attention = all.filter((item) => item.stage !== "HEALTHY");
  const shown = filter === "ALL" ? all : filter === "HEALTHY" ? healthy : attention;

  return (
    <div>
      <PageHeader title="Sức khỏe khách hàng" meta={result ? `${all.length} trung tâm đang hoạt động` : undefined} />

      <Tabs
        label="Nhóm trung tâm"
        active={filter}
        onChange={setFilter}
        items={[
          { id: "ATTENTION" as const, label: result ? `Cần chú ý · ${attention.length}` : "Cần chú ý" },
          { id: "HEALTHY" as const, label: result ? `Đang dùng tốt · ${healthy.length}` : "Đang dùng tốt" },
          { id: "ALL" as const, label: "Tất cả" },
        ]}
      />

      <div className="mt-5" aria-live="polite">
        {!result && !error ? <Spinner label="Đang đếm mức dùng" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {result?.isTruncated ? <Alert>Chỉ hiện {all.length} trung tâm mới nhất.</Alert> : null}
        {result && shown.length === 0 ? <Alert>Không có trung tâm nào trong nhóm này.</Alert> : null}
      </div>

      {shown.length ? (
        <div className="ui-table-wrap mt-3">
          <table className="ui-table">
            <thead>
              <tr>
                <th>Trung tâm</th><th>Tình trạng</th><th>Học viên</th><th>Lớp</th>
                <th>Buổi đã điểm danh (30 ngày)</th><th>Hóa đơn phát hành (60 ngày)</th><th>Nhân sự đăng nhập gần nhất</th><th>Liên hệ</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((item) => (
                <tr key={item.tenantId} className="ui-row-open" onClick={rowOpen(() => setViewing({ id: item.tenantId, name: item.name }))}>
                  <td>
                    <DrawerLink className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}?tab=care`} onOpen={() => setViewing({ id: item.tenantId, name: item.name })}>{item.name}</DrawerLink>
                    <span className="block text-muted">từ {formatDate(item.createdAt)}</span>
                  </td>
                  <td>
                    <Badge tone={STAGES[item.stage].tone}>{STAGES[item.stage].label}</Badge>
                    {STAGES[item.stage].next ? <span className="mt-1 block text-muted">{STAGES[item.stage].next}</span> : null}
                  </td>
                  <td>{count(item.activeStudents)}</td>
                  <td>{count(item.activeClasses)}</td>
                  <td>{count(item.completedSessions)}</td>
                  <td>{count(item.issuedInvoices)}</td>
                  <td>{item.lastStaffSignInAt ? formatDateTime(item.lastStaffSignInAt) : "Chưa lần nào"}</td>
                  <td>
                    {item.contactName ? <span className="block">{item.contactName}</span> : null}
                    {item.contactPhone ? <a className="ui-link" href={`tel:${item.contactPhone.replace(/[^+0-9]/g, "")}`}>{formatPhone(item.contactPhone)}</a> : <span className="text-muted">Chưa có số</span>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}
      {viewing ? <TenantDrawer tenant={viewing} tab="care" onClose={() => setViewing(undefined)} /> : null}
    </div>
  );
}
