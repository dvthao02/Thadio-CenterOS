"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { STAFF_ROLE_LABELS } from "@/features/management/staff/staff-presenter";
import { TENANT_PERMISSION_GROUPS } from "@/lib/tenant-permission-labels";
import { listAuditEvents } from "@/services/audit-service";
import type { AuditCategory, AuditEntry } from "@/types/audit";
import type { PageResponse } from "@/types/api";
import type { StaffRole } from "@/types/staff";
import { PLATFORM_AUDIT_READ } from "@/types/auth";

import { PLATFORM_PERMISSION_GROUPS } from "./permission-labels";
import { usePlatformPermission } from "./platform-access";

const ACTIONS: Record<string, string> = {
  "tenant.created": "Tạo trung tâm",
  "tenant.updated": "Sửa thông tin trung tâm",
  "tenant.suspended": "Tạm khóa trung tâm",
  "tenant.reactivated": "Mở lại trung tâm",
  "tenant.archived": "Lưu trữ trung tâm",
  "tenant.provisioned": "Tạo dữ liệu trung tâm xong",
  "tenant.provisioning_failed": "Tạo dữ liệu trung tâm lỗi",
  "tenant.provision_retried": "Thử tạo lại dữ liệu",
  "subscription.changed": "Đổi thuê bao",
  "subscription.cancelled": "Hủy thuê bao",
  "saas_payment.recorded": "Ghi thu thuê bao",
  "saas_payment.voided": "Hủy khoản thu thuê bao",
  "plan.updated": "Sửa gói dịch vụ",
  "plan.created": "Thêm gói dịch vụ",
  "subscription.exported": "Xuất danh sách trung tâm",
  "saas_payment.exported": "Xuất danh sách thanh toán",
  "announcement.published": "Đăng thông báo",
  "announcement.stopped": "Gỡ thông báo",
  "billing_settings.updated": "Sửa cài đặt dùng thử",
  "backup.requested": "Yêu cầu sao lưu",
  "support_case.created": "Ghi yêu cầu hỗ trợ",
  "support_case.status_changed": "Đổi trạng thái hỗ trợ",
  "care_note.created": "Ghi chú chăm sóc",
  "care_note.follow_up_done": "Làm xong lịch hẹn",
  "staff_role.created": "Thêm vai nhân viên ClassOS",
  "staff_role.updated": "Đổi quyền vai nhân viên ClassOS",
  "staff_role.deleted": "Xóa vai nhân viên ClassOS",
  "staff_role.assigned": "Gán vai nhân viên ClassOS",
  "tenant_role.permissions_changed": "Đổi quyền vai trong trung tâm",
  "tenant_role.created": "Thêm vai trong trung tâm",
  "tenant_role.updated": "Sửa vai trong trung tâm",
  "tenant_role.deleted": "Xóa vai trong trung tâm",
  "membership.granted": "Cấp quyền vào trung tâm",
  "membership.roles_changed": "Đổi vai trò",
  "membership.revoked": "Thu hồi quyền vào trung tâm",
  "user.created": "Tạo tài khoản",
  "user.disabled": "Khóa tài khoản",
  "user.enabled": "Mở khóa tài khoản",
  "user.sessions_revoked": "Đăng xuất mọi thiết bị",
  "user.mfa_enabled": "Bật xác thực hai lớp",
  "user.mfa_disabled": "Tự tắt xác thực hai lớp",
  "user.mfa_reset": "Quản trị gỡ xác thực hai lớp",
  "user.password_changed": "Đổi mật khẩu",
  "user.password_link_issued": "Cấp link đặt mật khẩu",
  "user.password_reset_by_link": "Đặt mật khẩu bằng link",
  "platform_admin.granted": "Cấp quyền quản trị",
  "platform_admin.revoked": "Gỡ quyền quản trị",
  "user.login_succeeded": "Đăng nhập",
  "user.login_failed": "Đăng nhập sai",
  "user.login_locked": "Khóa tạm do sai nhiều lần",
};

const REASONS: Record<string, string> = {
  REQUESTED_BY_OWNER: "Theo yêu cầu",
  NON_PAYMENT: "Chưa thanh toán",
  POLICY_VIOLATION: "Vi phạm chính sách",
  OTHER: "Lý do khác",
};

const isSignIn = (action: string) => action.startsWith("user.login");

function actorLabel(entry: AuditEntry): string {
  if (entry.actorName) return entry.actorName;
  // Có mã mà không còn tên: tài khoản đã bị xóa khỏi database, không phải hệ thống làm.
  if (entry.actorUserId) return "Tài khoản không còn";
  return isSignIn(entry.action) || entry.action === "user.password_reset_by_link" ? "Chưa đăng nhập" : "Hệ thống";
}

const PERMISSION_LABELS = new Map([...PLATFORM_PERMISSION_GROUPS, ...TENANT_PERMISSION_GROUPS].flatMap((group) => group.items));

/** `+student.create,-payment.read` thành chữ đọc được. */
function permissionChanges(value: string): string {
  return value.split(",").filter(Boolean).map((part) => `${part[0] === "+" ? "Thêm" : "Bỏ"}: ${PERMISSION_LABELS.get(part.slice(1)) ?? part.slice(1)}`).join("; ");
}

function detail(entry: AuditEntry): string {
  if (entry.action === "staff_role.updated" || entry.action === "tenant_role.updated") return permissionChanges(entry.newValue ?? "");
  if (entry.action === "tenant_role.permissions_changed") {
    return [STAFF_ROLE_LABELS[entry.oldValue as StaffRole] ?? entry.oldValue, permissionChanges(entry.newValue ?? "")].filter(Boolean).join(" · ");
  }
  // Giá trị là mã vai nội bộ, người đọc không dùng được.
  if (entry.action === "staff_role.assigned" || entry.action.startsWith("tenant_role.")) return "";
  if (entry.action === "user.login_failed") return entry.newValue === "MFA" ? "Sai mã hai lớp" : "Sai mật khẩu";
  if (entry.action === "user.login_succeeded") return entry.newValue === "MFA" ? "Có xác thực hai lớp" : "";
  const change = [entry.oldValue, entry.newValue].filter(Boolean).join(" → ");
  return [change, entry.reason ? (REASONS[entry.reason] ?? entry.reason) : ""].filter(Boolean).join(" · ");
}

export function AuditLog({ userId, tenantId, embedded = false }: { userId?: string; tenantId?: string; embedded?: boolean }) {
  const canView = usePlatformPermission(PLATFORM_AUDIT_READ);
  // Mở từ một tài khoản thì cần cả đăng nhập; còn lại ưu tiên thao tác quản trị để đăng nhập không che mất.
  const [category, setCategory] = useState<AuditCategory | "">(userId || tenantId ? "" : "CHANGES");
  const [action, setAction] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<AuditEntry>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      setResult(await listAuditEvents({ category, action, userId, tenantId, from, to, page, size: 20 }));
    } catch (reason) {
      setError(reason);
    } finally {
      setIsLoading(false);
    }
  }, [action, category, from, page, tenantId, to, userId]);

  useEffect(() => {
    if (!canView) return;
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  if (!canView) return <Alert>Tài khoản không có quyền xem nhật ký.</Alert>;

  const actionOptions = Object.entries(ACTIONS).filter(([code]) => !category || isSignIn(code) === (category === "SIGN_IN"));

  return (
    <div>
      {embedded ? null : <PageHeader title="Audit Logs" meta={result ? `${result.totalItems} sự kiện` : undefined} />}

      {!embedded && (userId || tenantId) ? (
        <Alert className="mb-3">
          Đang lọc theo một {userId ? "tài khoản" : "trung tâm"}. <Link className="ui-link" href="/platform/audit">Xem tất cả</Link>
        </Alert>
      ) : null}

      <Card className="grid gap-3 p-3 md:grid-cols-4">
        <div>
          <label htmlFor="audit-category" className="block text-sm font-semibold">Nhóm</label>
          <select id="audit-category" className="mt-1 w-full" value={category} onChange={(event) => { setCategory(event.target.value as AuditCategory | ""); setAction(""); setPage(0); }}>
            <option value="CHANGES">Thao tác và thay đổi</option>
            <option value="SIGN_IN">Đăng nhập</option>
            <option value="">Tất cả</option>
          </select>
        </div>
        <div>
          <label htmlFor="audit-action" className="block text-sm font-semibold">Hành động</label>
          <select id="audit-action" className="mt-1 w-full" value={action} onChange={(event) => { setAction(event.target.value); setPage(0); }}>
            <option value="">Mọi hành động</option>
            {actionOptions.map(([code, label]) => <option key={code} value={code}>{label}</option>)}
          </select>
        </div>
        <div>
          <label htmlFor="audit-from" className="block text-sm font-semibold">Từ ngày</label>
          <Input id="audit-from" type="date" className="mt-1" value={from} max={to || undefined} onChange={(event) => { setFrom(event.target.value); setPage(0); }} />
        </div>
        <div>
          <label htmlFor="audit-to" className="block text-sm font-semibold">Đến ngày</label>
          <Input id="audit-to" type="date" className="mt-1" value={to} min={from || undefined} onChange={(event) => { setTo(event.target.value); setPage(0); }} />
        </div>
      </Card>

      <div className="mt-5" aria-live="polite">
        {isLoading ? <Spinner label="Đang tải nhật ký" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Không có sự kiện nào phù hợp.</Alert> : null}
      </div>

      {!isLoading && !error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table">
              <thead>
                <tr><th>Thời điểm</th><th>Hành động</th><th>Người thực hiện</th><th>Đối tượng</th><th>Chi tiết</th></tr>
              </thead>
              <tbody>
                {result.items.map((entry) => (
                  <tr key={entry.id}>
                    <td className="whitespace-nowrap">{formatDateTime(entry.occurredAt)}</td>
                    <td>{ACTIONS[entry.action] ?? entry.action}</td>
                    <td>{actorLabel(entry)}</td>
                    <td>
                      {entry.subjectUserId ? <Link className="ui-link block" href={`/platform/accounts/${entry.subjectUserId}`}>{entry.subjectName}</Link> : null}
                      {entry.tenantId ? <Link className="ui-link block" href={`/platform/tenants/${entry.tenantId}`}>{entry.tenantName ?? "Trung tâm"}</Link> : null}
                    </td>
                    <td className="break-all text-muted">{detail(entry)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="mt-5 flex items-center justify-between">
            <Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
            <span className="text-sm text-muted">Trang {result.page + 1} · {result.totalItems} sự kiện</span>
            <Button variant="secondary" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
          </div>
        </>
      ) : null}
    </div>
  );
}
