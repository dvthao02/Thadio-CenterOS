"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { getAccount, removePlatformAdmin, runAccountAction } from "@/services/account-service";
import type { AccountAction, AccountDetail } from "@/types/account";
import { PLATFORM_ACCESS_MANAGE, PLATFORM_USER_MANAGE, PLATFORM_USER_READ, PLATFORM_USER_RECOVER } from "@/types/auth";
import type { ReasonCode } from "@/types/tenant";

import { EMPTY_CONFIRMATION, IdentityFields, toConfirmation } from "./identity-fields";
import { OwnerPasswordLink } from "./owner-password-link";
import { usePlatformPermission } from "./platform-access";

const REASONS: Array<{ value: ReasonCode; label: string }> = [
  { value: "REQUESTED_BY_OWNER", label: "Theo yêu cầu của chủ tài khoản" },
  { value: "POLICY_VIOLATION", label: "Vi phạm chính sách" },
  { value: "OTHER", label: "Lý do khác (ví dụ nghi bị lộ)" },
];

const ACTIONS: Record<AccountAction, { label: string; confirm: string; done: string }> = {
  disable: { label: "Khóa tài khoản", confirm: "Người này bị đăng xuất ngay và không đăng nhập được cho tới khi mở lại.", done: "Đã khóa tài khoản." },
  enable: { label: "Mở khóa", confirm: "Người này đăng nhập lại được bằng mật khẩu cũ.", done: "Đã mở khóa tài khoản." },
  "revoke-sessions": { label: "Đăng xuất mọi thiết bị", confirm: "Mọi phiên đang mở bị thu hồi. Mật khẩu không đổi.", done: "Đã đăng xuất mọi thiết bị." },
  "mfa/reset": { label: "Gỡ xác thực hai lớp", confirm: "Chỉ làm khi người này mất thiết bị và mã khôi phục, và bạn đã xác minh đúng là họ.", done: "Đã gỡ xác thực hai lớp." },
};

/** Gỡ quyền quản trị của người khác: nhập lại mật khẩu; máy chủ luôn giữ ít nhất một quản trị. */
function RemoveAdmin({ userId, name, onRemoved }: { userId: string; name: string; onRemoved: (account: AccountDetail) => void }) {
  const [isOpen, setIsOpen] = useState(false);
  const [confirmation, setConfirmation] = useState(EMPTY_CONFIRMATION);
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsSubmitting(true);
    try {
      onRemoved(await removePlatformAdmin(userId, toConfirmation(confirmation)));
    } catch (failure) {
      setError(failure);
      setIsSubmitting(false);
    }
  }

  return (
    <Card className="mt-3 p-4">
      <h2>Quyền quản trị</h2>
      <Button className="mt-2" variant="danger" onClick={() => setIsOpen(true)}>Gỡ quyền quản trị</Button>
      {isOpen ? (
        <Dialog variant="center" title={`Gỡ quyền quản trị của ${name}`} onClose={() => setIsOpen(false)}>
        <form onSubmit={submit}>
          <Alert tone="warning">{name} bị đăng xuất ngay và không vào được Admin Portal nữa.</Alert>
          <IdentityFields id="remove-admin" value={confirmation} onChange={setConfirmation} disabled={isSubmitting} />
          {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
          <div className="mt-3 flex gap-2">
            <Button type="submit" variant="danger" disabled={isSubmitting}>{isSubmitting ? "Đang gỡ…" : "Xác nhận gỡ"}</Button>
            <Button variant="secondary" disabled={isSubmitting} onClick={() => setIsOpen(false)}>Hủy</Button>
          </div>
        </form>
        </Dialog>
      ) : null}
    </Card>
  );
}

const ROLE_LABELS: Record<string, string> = {
  OWNER: "Chủ trung tâm", MANAGER: "Quản lý", TEACHER: "Giáo viên", ACCOUNTANT: "Kế toán", GUARDIAN: "Phụ huynh", CUSTOM: "Vai riêng",
};

export function AccountDetailView({ id }: { id: string }) {
  const canManage = usePlatformPermission(PLATFORM_USER_READ);
  const canAct = usePlatformPermission(PLATFORM_USER_MANAGE);
  const canRecover = usePlatformPermission(PLATFORM_USER_RECOVER);
  const canAccess = usePlatformPermission(PLATFORM_ACCESS_MANAGE);
  const [account, setAccount] = useState<AccountDetail>();
  const [reason, setReason] = useState<ReasonCode>("REQUESTED_BY_OWNER");
  const [confirming, setConfirming] = useState<AccountAction>();
  const [message, setMessage] = useState("");
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const load = useCallback(async () => {
    setIsLoading(true);
    try { setAccount(await getAccount(id)); } catch (reasonValue) { setError(reasonValue); } finally { setIsLoading(false); }
  }, [id]);

  useEffect(() => {
    if (!canManage) return;
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canManage, load]);

  async function run(action: AccountAction) {
    setIsSubmitting(true);
    setError(undefined);
    setMessage("");
    try {
      setAccount(await runAccountAction(id, action, reason));
      setMessage(ACTIONS[action].done);
      setConfirming(undefined);
    } catch (reasonValue) {
      setError(reasonValue);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (!canManage) return <Alert>Tài khoản không có quyền quản lý người dùng.</Alert>;
  if (isLoading) return <Spinner label="Đang tải tài khoản" />;
  if (!account) return error ? <ErrorNotice error={error} /> : null;

  const isActive = account.status === "ACTIVE";
  const ownedTenants = account.memberships.filter((item) => item.roles.includes("OWNER")).map((item) => item.tenantName);
  // Tài khoản nhân viên ClassOS chỉ người toàn quyền thao tác được.
  const mayAct = canAct && (!account.hasPlatformRole || canAccess);
  const actions: AccountAction[] = [
    ...(mayAct ? [isActive ? "disable" : "enable", "revoke-sessions"] as const : []),
    ...(canRecover && account.hasMfa && !account.hasPlatformRole ? (["mfa/reset"] as const) : []),
  ];

  return (
    <div>
      <PageHeader back={{ href: "/platform/accounts", label: "Danh sách tài khoản" }} title={account.displayName} actions={<Badge tone={isActive ? "success" : "danger"}>{isActive ? "Hoạt động" : "Đã khóa"}</Badge>} />
      {message ? <Alert tone="success" className="mb-3">{message}</Alert> : null}
      {error ? <div className="mb-3"><ErrorNotice error={error} /></div> : null}

      <div className="grid gap-3 lg:grid-cols-2">
        <Card className="p-4">
          <h2>Thông tin</h2>
          <dl className="mt-4 grid gap-3 text-sm">
            <div><dt className="text-muted">Email</dt><dd className="mt-1 break-all">{account.email ?? "Không có"}</dd></div>
            <div><dt className="text-muted">Số điện thoại</dt><dd className="mt-1">{account.phone ?? "Không có"}</dd></div>
            <div><dt className="text-muted">Ngày tạo</dt><dd className="mt-1">{formatDateTime(account.createdAt)}</dd></div>
            <div><dt className="text-muted">Đăng nhập gần nhất</dt><dd className="mt-1">{account.lastSignInAt ? formatDateTime(account.lastSignInAt) : "Chưa từng"}</dd></div>
            <div><dt className="text-muted">Phiên đang mở</dt><dd className="mt-1">{account.activeSessionCount}</dd></div>
            <div><dt className="text-muted">Xác thực hai lớp</dt><dd className="mt-1">{account.hasMfa ? "Đã bật" : "Chưa bật"}</dd></div>
          </dl>
        </Card>
        <Card className="p-4">
          <h2>Trung tâm và vai trò</h2>
          {account.memberships.length ? (
            <ul className="mt-4 space-y-3">
              {account.memberships.map((item) => (
                <li key={item.tenantId}>
                  <Link className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`}>{item.tenantName}</Link>
                  <span className="block text-sm text-muted">{item.roles.map((role) => ROLE_LABELS[role] ?? role).join(", ") || "Không có vai trò"}{item.status === "ACTIVE" ? "" : " · đã ngừng"}</span>
                </li>
              ))}
            </ul>
          ) : <p className="mt-3 text-sm text-muted">Không thuộc trung tâm nào.</p>}
        </Card>
      </div>

      {account.isFullAdmin && !account.isCurrentUser && canAccess ? <RemoveAdmin userId={account.id} name={account.displayName} onRemoved={(next) => { setAccount(next); setMessage("Đã gỡ quyền quản trị."); }} /> : null}

      <Card className="mt-3 p-4">
        <h2>Hỗ trợ tài khoản</h2>
        <Link className="ui-link mt-1 inline-block text-sm" href={`/platform/audit?userId=${account.id}`}>Xem nhật ký của tài khoản này</Link>
        {account.isCurrentUser ? (
          <p className="mt-2 text-sm text-muted">Đây là tài khoản của bạn. Đổi mật khẩu và xác thực hai lớp ở trang <Link className="ui-link" href="/account/security">Bảo mật tài khoản</Link>.</p>
        ) : (
          <>
            {account.hasPlatformRole ? <p className="mt-2 text-sm text-muted">Tài khoản nhân viên ClassOS: không cấp link đặt mật khẩu và không gỡ xác thực hai lớp ở đây.</p> : null}
            {canRecover && isActive && !account.hasPlatformRole ? <OwnerPasswordLink userId={account.id} name={account.displayName} /> : null}
            <label htmlFor="account-reason" className="mt-4 block text-sm font-semibold">Lý do</label>
            <select id="account-reason" className="mt-1 w-full sm:max-w-md" value={reason} onChange={(event) => setReason(event.target.value as ReasonCode)}>
              {REASONS.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
            </select>
            {confirming ? (
              <>
                <Alert className="mt-3">
                  {ACTIONS[confirming].confirm}
                  {confirming === "disable" && ownedTenants.length ? ` Tài khoản này là chủ của: ${ownedTenants.join(", ")}.` : ""}
                </Alert>
                <div className="mt-2 flex gap-2">
                  <Button disabled={isSubmitting} onClick={() => void run(confirming)}>{isSubmitting ? "Đang xử lý…" : "Xác nhận"}</Button>
                  <Button variant="secondary" disabled={isSubmitting} onClick={() => setConfirming(undefined)}>Hủy</Button>
                </div>
              </>
            ) : (
              <div className="mt-3 flex flex-wrap gap-2">
                {actions.map((action) => (
                  <Button key={action} variant={action === "disable" ? "danger" : "secondary"} onClick={() => { setMessage(""); setError(undefined); setConfirming(action); }}>{ACTIONS[action].label}</Button>
                ))}
              </div>
            )}
          </>
        )}
      </Card>
    </div>
  );
}
