"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { DrawerLink } from "@/components/ui/layers";
import { Pager } from "@/components/ui/pager";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
import { useToast } from "@/components/ui/toast";
import { formatDateTime, formatPhone } from "@/lib/utils";
import { approveRegistration, listRegistrations, rejectRegistration } from "@/services/registration-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_TENANT_MANAGE, PLATFORM_TENANT_READ } from "@/types/auth";
import type { RegistrationRequest, RegistrationStatus, RejectReason } from "@/types/registration";

import { useExistingAccount } from "./existing-account";
import { usePlatformPermission } from "./platform-access";
import { TenantDrawer } from "./tenant-drawer";
import type { TenantTab } from "./tenant-tabs";

const REASONS: Record<RejectReason, string> = {
  DUPLICATE: "Đăng ký trùng",
  UNREACHABLE: "Không liên hệ được",
  SPAM: "Spam hoặc thông tin giả",
  NOT_SUITABLE: "Chưa phù hợp",
  OTHER: "Lý do khác",
};

/** Gợi ý đường dẫn từ tên trung tâm; người duyệt sửa được. */
export function suggestSlug(name: string): string {
  return name.normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[đĐ]/g, "d").toLowerCase()
    .replace(/[^a-z0-9]+/g, "-").slice(0, 63).replace(/^-+|-+$/g, "");
}

function ApproveForm({ request, onDone }: { request: RegistrationRequest; onDone: (tenantId: string) => void }) {
  const [name, setName] = useState(request.centerName);
  const [slug, setSlug] = useState(() => suggestSlug(request.centerName));
  const [ownerIdentifier, setOwnerIdentifier] = useState(request.phone);
  const [ownerDisplayName, setOwnerDisplayName] = useState(request.contactName);
  const existing = useExistingAccount(ownerIdentifier);
  const [error, setError] = useState<unknown>();
  const [isSaving, setIsSaving] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSaving(true);
    setError(undefined);
    try {
      const tenant = await approveRegistration(request.id, { name: name.trim(), slug: slug.trim(), ownerIdentifier: ownerIdentifier.trim(), ownerDisplayName: ownerDisplayName.trim(), ...existing.request });
      onDone(tenant.id);
    } catch (reason) {
      existing.note(reason);
      setError(reason);
      setIsSaving(false);
    }
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <p className="text-sm text-muted">Duyệt sẽ tạo trung tâm dùng thử và tài khoản chủ. Hãy gọi xác minh số điện thoại trước. Không có email nào được gửi: ở trang trung tâm, bạn tạo link đặt mật khẩu rồi gửi cho chủ.</p>
      <div><label htmlFor="approve-name" className="mb-1 block text-sm font-semibold">Tên trung tâm</label><Input id="approve-name" required maxLength={100} value={name} onChange={(event) => setName(event.target.value)} disabled={isSaving} /></div>
      <div><label htmlFor="approve-slug" className="mb-1 block text-sm font-semibold">Đường dẫn</label><Input id="approve-slug" required maxLength={63} pattern="[a-z0-9]+(?:-[a-z0-9]+)*" value={slug} onChange={(event) => setSlug(event.target.value.toLowerCase())} disabled={isSaving} /></div>
      <div><label htmlFor="approve-owner" className="mb-1 block text-sm font-semibold">Chủ đăng nhập bằng</label><Input id="approve-owner" required maxLength={254} value={ownerIdentifier} onChange={(event) => setOwnerIdentifier(event.target.value)} disabled={isSaving} />{request.email ? <p className="mt-1 text-xs text-muted">Người đăng ký cũng để lại email: {request.email}</p> : null}</div>
      <div><label htmlFor="approve-owner-name" className="mb-1 block text-sm font-semibold">Tên chủ</label><Input id="approve-owner-name" required maxLength={100} value={ownerDisplayName} onChange={(event) => setOwnerDisplayName(event.target.value)} disabled={isSaving} /></div>
      {error ? <ErrorNotice error={error} /> : null}
      {existing.field}
      <Button type="submit" icon="done" disabled={isSaving}>{isSaving ? "Đang tạo…" : "Duyệt và tạo trung tâm"}</Button>
    </form>
  );
}

function RejectForm({ request, onDone }: { request: RegistrationRequest; onDone: () => void }) {
  const [reason, setReason] = useState<RejectReason | "">("");
  const [error, setError] = useState<unknown>();
  const [isSaving, setIsSaving] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!reason) return;
    setIsSaving(true);
    setError(undefined);
    try {
      await rejectRegistration(request.id, reason);
      onDone();
    } catch (failure) {
      setError(failure);
      setIsSaving(false);
    }
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <p className="text-sm">Không tạo trung tâm nào. Người đăng ký không nhận thông báo tự động.</p>
      <div>
        <label htmlFor="reject-reason" className="mb-1 block text-sm font-semibold">Lý do</label>
        <select id="reject-reason" required className="w-full" value={reason} onChange={(event) => setReason(event.target.value as RejectReason | "")}>
          <option value="">Chọn lý do</option>
          {Object.entries(REASONS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select>
      </div>
      {error ? <ErrorNotice error={error} /> : null}
      <Button type="submit" variant="danger" icon="ban" disabled={isSaving || !reason}>Từ chối đăng ký</Button>
    </form>
  );
}

export function RegistrationList() {
  const notify = useToast();
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const canDecide = usePlatformPermission(PLATFORM_TENANT_MANAGE);
  const [status, setStatus] = useState<RegistrationStatus>("PENDING");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<RegistrationRequest>>();
  const [error, setError] = useState<unknown>();
  const [approving, setApproving] = useState<RegistrationRequest>();
  const [rejecting, setRejecting] = useState<RegistrationRequest>();
  const [viewing, setViewing] = useState<{ id: string; name: string; tab?: TenantTab }>();

  const load = useCallback(async () => {
    setResult(undefined);
    setError(undefined);
    try {
      setResult(await listRegistrations(status, page));
    } catch (reason) {
      setError(reason);
    }
  }, [page, status]);

  useEffect(() => {
    if (!canView) return;
    // Hoãn một tick: load() đặt state ngay đầu hàm.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  if (!canView) return <Alert>Tài khoản không có quyền xem đăng ký.</Alert>;

  return (
    <div>
      <PageHeader title="Đăng ký chờ duyệt" meta={result ? `${result.totalItems} đăng ký` : undefined} />
      <p className="mb-3 text-sm text-muted">Trang để trung tâm tự đăng ký: <Link className="ui-link" href="/register" target="_blank">/register</Link></p>

      <Tabs
        label="Trạng thái đăng ký"
        active={status}
        onChange={(next) => { setStatus(next); setPage(0); }}
        items={[
          { id: "PENDING" as const, label: "Chờ duyệt" },
          { id: "APPROVED" as const, label: "Đã duyệt" },
          { id: "REJECTED" as const, label: "Đã từ chối" },
        ]}
      />

      <div className="mt-5" aria-live="polite">
        {!result && !error ? <Spinner label="Đang tải đăng ký" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {result && result.items.length === 0 ? <Alert>Không có đăng ký nào.</Alert> : null}
      </div>

      {result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table">
              <thead>
                <tr><th>Trung tâm</th><th>Người liên hệ</th><th>Ghi chú của họ</th><th>Gửi lúc</th><th>{status === "PENDING" ? "Thao tác" : "Kết quả"}</th></tr>
              </thead>
              <tbody>
                {result.items.map((item) => (
                  <tr key={item.id}>
                    <td className="font-semibold">{item.centerName}</td>
                    <td>
                      <span className="block">{item.contactName}</span>
                      <a className="ui-link block" href={`tel:${item.phone}`}>{formatPhone(item.phone)}</a>
                      {item.email ? <span className="block text-muted">{item.email}</span> : null}
                      {item.existingAccountName ? <span className="block text-warning">Số hoặc email đã có tài khoản: {item.existingAccountName}</span> : null}
                    </td>
                    <td className="max-w-72 whitespace-pre-wrap">{item.note ?? <span className="text-muted">—</span>}</td>
                    <td>{formatDateTime(item.createdAt)}</td>
                    <td>
                      {status === "PENDING" ? (canDecide ? (
                        <div className="flex justify-end gap-1">
                          <Button size="sm" icon="done" aria-label={`Duyệt: ${item.centerName}`} onClick={() => setApproving(item)}>Duyệt</Button>
                          <IconButton icon="ban" label={`Từ chối: ${item.centerName}`} onClick={() => setRejecting(item)} />
                        </div>
                      ) : null) : (
                        <>
                          {item.tenantId ? <DrawerLink className="ui-link block" href={`/platform/tenants/${item.tenantId}`} onOpen={() => setViewing({ id: item.tenantId!, name: item.centerName })}>Mở trung tâm</DrawerLink> : <span className="block">{item.reason ? REASONS[item.reason] : ""}</span>}
                          <span className="block text-muted">{item.decidedByName}{item.decidedAt ? ` · ${formatDateTime(item.decidedAt)}` : ""}</span>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={page} size={result.size} total={result.totalItems} unit="đăng ký" onPage={setPage} />
        </>
      ) : null}

      {approving ? (
        <Dialog title={`Duyệt đăng ký: ${approving.centerName}`} onClose={() => setApproving(undefined)}>
          <ApproveForm request={approving} onDone={(tenantId) => { notify("Đã tạo trung tâm. Tiếp theo: tạo link đặt mật khẩu cho chủ."); setViewing({ id: tenantId, name: approving.centerName, tab: "people" }); setApproving(undefined); void load(); }} />
        </Dialog>
      ) : null}
      {viewing ? <TenantDrawer tenant={viewing} tab={viewing.tab} onClose={() => setViewing(undefined)} /> : null}
      {rejecting ? (
        <Dialog variant="center" title={`Từ chối đăng ký: ${rejecting.centerName}`} onClose={() => setRejecting(undefined)}>
          <RejectForm request={rejecting} onDone={() => { setRejecting(undefined); notify("Đã từ chối đăng ký."); void load(); }} />
        </Dialog>
      ) : null}
    </div>
  );
}
