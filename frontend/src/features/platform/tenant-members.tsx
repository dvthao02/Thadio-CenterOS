"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { Pager } from "@/components/ui/pager";
import { RowMenu } from "@/components/ui/row-menu";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
import { useToast } from "@/components/ui/toast";
import { formatDateTime, formatPhone } from "@/lib/utils";
import { runAccountAction } from "@/services/account-service";
import { addTenantMember, listTenantMembers, removeTenantMember } from "@/services/tenant-service";
import type { AccountAction } from "@/types/account";
import type { PageResponse } from "@/types/api";
import { PLATFORM_OWNER_MANAGE, PLATFORM_USER_MANAGE, PLATFORM_USER_READ, PLATFORM_USER_RECOVER } from "@/types/auth";
import type { PasswordLink, ReasonCode, TenantDetail, TenantMember } from "@/types/tenant";

import { AccountDetailView } from "./account-detail-view";
import { useExistingAccount } from "./existing-account";
import { EMPTY_CONFIRMATION, IdentityFields, toConfirmation } from "@/components/identity-fields";
import { OneTimeLink } from "@/components/one-time-link";
import { PasswordLinkDialog } from "./owner-password-link";
import { usePlatformPermission } from "./platform-access";
import { ReasonConfirm } from "./reason-confirm";

const ROLE_LABELS: Record<string, string> = { OWNER: "Chủ trung tâm", MANAGER: "Quản lý", TEACHER: "Giáo viên", ACCOUNTANT: "Kế toán", GUARDIAN: "Phụ huynh" };
const ADDABLE_ROLES = ["MANAGER", "TEACHER", "ACCOUNTANT"];

const REASONS: Array<{ value: ReasonCode; label: string }> = [
  { value: "REQUESTED_BY_OWNER", label: "Theo yêu cầu của chủ tài khoản" },
  { value: "POLICY_VIOLATION", label: "Vi phạm chính sách" },
  { value: "OTHER", label: "Lý do khác (ví dụ nghi bị lộ)" },
];

const ACTION_TEXT: Record<AccountAction, { title: string; effect: string; done: string }> = {
  disable: { title: "Khóa tài khoản", effect: "Người này bị đăng xuất ngay và không đăng nhập được cho tới khi mở lại.", done: "Đã khóa tài khoản." },
  enable: { title: "Mở khóa tài khoản", effect: "Người này đăng nhập lại được bằng mật khẩu cũ.", done: "Đã mở khóa tài khoản." },
  "revoke-sessions": { title: "Đăng xuất mọi thiết bị", effect: "Mọi phiên đang mở bị thu hồi. Mật khẩu không đổi.", done: "Đã đăng xuất mọi thiết bị." },
  "mfa/reset": { title: "Gỡ xác thực hai lớp", effect: "Chỉ làm khi người này mất thiết bị và mã khôi phục, và bạn đã xác minh đúng là họ.", done: "Đã gỡ xác thực hai lớp." },
};

type Step = { kind: "account"; member: TenantMember; action: AccountAction } | { kind: "link" | "remove" | "view"; member: TenantMember } | { kind: "add" };

/** Tài khoản đăng nhập của trung tâm: xem và hỗ trợ ngay tại đây. Không ai xem được mật khẩu; muốn đổi thì cấp link để chính chủ đặt. */
export function TenantMembers({ tenant }: { tenant: TenantDetail }) {
  const canRead = usePlatformPermission(PLATFORM_USER_READ);
  const canAct = usePlatformPermission(PLATFORM_USER_MANAGE);
  const canRecover = usePlatformPermission(PLATFORM_USER_RECOVER);
  const canGrant = usePlatformPermission(PLATFORM_OWNER_MANAGE) && tenant.status !== "ARCHIVED";
  const notify = useToast();
  const [group, setGroup] = useState<"staff" | "guardians">("staff");
  const [search, setSearch] = useState("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [data, setData] = useState<PageResponse<TenantMember>>();
  const [error, setError] = useState<unknown>();
  const [step, setStep] = useState<Step>();

  const load = useCallback(async () => {
    setError(undefined);
    try { setData(await listTenantMembers(tenant.id, { guardians: group === "guardians", q: query, page })); }
    catch (failure) { setError(failure); }
  }, [group, page, query, tenant.id]);

  useEffect(() => {
    if (!canRead) return;
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canRead, load]);

  if (!canRead) return null;

  function show(next: () => void) {
    next();
    setPage(0);
    setData(undefined);
  }

  function actionsOf(member: TenantMember) {
    const open = (action: AccountAction) => () => setStep({ kind: "account", member, action });
    const isActive = member.accountStatus === "ACTIVE";
    return [
      ...(canRecover && isActive ? [{ label: "Link đặt mật khẩu", icon: "key" as const, onSelect: () => setStep({ kind: "link", member }) }] : []),
      ...(canAct ? [{ label: isActive ? "Khóa tài khoản" : "Mở khóa", icon: isActive ? "lock" as const : "unlock" as const, onSelect: open(isActive ? "disable" : "enable") }, { label: "Đăng xuất mọi thiết bị", icon: "logout" as const, onSelect: open("revoke-sessions") }] : []),
      ...(canRecover && member.hasMfa ? [{ label: "Gỡ xác thực hai lớp", icon: "shield" as const, onSelect: open("mfa/reset") }] : []),
      ...(canGrant && group === "staff" && !member.roles.includes("OWNER") ? [{ label: "Gỡ khỏi nhân sự", icon: "userMinus" as const, onSelect: () => setStep({ kind: "remove", member }) }] : []),
    ];
  }

  function closeAndReload() {
    setStep(undefined);
    void load();
  }

  return (
    <Card className="p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2>Tài khoản đăng nhập</h2>
        {canGrant ? <Button size="sm" icon="userPlus" onClick={() => setStep({ kind: "add" })}>Thêm tài khoản</Button> : null}
      </div>
      <div className="mt-2">
        <Tabs label="Nhóm tài khoản" items={[{ id: "staff", label: "Nhân sự" }, { id: "guardians", label: "Phụ huynh" }]} active={group} onChange={(next) => show(() => setGroup(next))} />
      </div>
      <form className="mt-3 flex gap-2 sm:max-w-md" role="search" onSubmit={(event: FormEvent) => { event.preventDefault(); show(() => setQuery(search.trim())); }}>
        <Input aria-label="Tìm tài khoản" placeholder="Tên, email hoặc số điện thoại" maxLength={100} value={search} onChange={(event) => setSearch(event.target.value)} />
        <IconButton type="submit" icon="search" label="Tìm" variant="secondary" size="md" />
      </form>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!data && !error ? <div className="mt-3"><Spinner label="Đang tải tài khoản" /></div> : null}
      {data && !data.items.length ? <p className="mt-3 text-sm text-muted">Không có tài khoản phù hợp.</p> : null}
      {data?.items.length ? (
        <div className="ui-table-wrap mt-3">
          <table className="ui-table ui-table--stack">
            <thead><tr><th>Họ tên</th><th>Đăng nhập bằng</th><th>Vai</th><th>Trạng thái</th><th>Vào gần nhất</th><th><span className="sr-only">Thao tác</span></th></tr></thead>
            <tbody>
              {data.items.map((member) => {
                const actions = actionsOf(member);
                return (
                  <tr key={member.userId} className="ui-row-open" onClick={rowOpen(() => setStep({ kind: "view", member }))}>
                    <td data-label="Họ tên"><DrawerLink className="ui-link font-semibold" href={`/platform/accounts/${member.userId}`} onOpen={() => setStep({ kind: "view", member })}>{member.displayName}</DrawerLink></td>
                    <td data-label="Đăng nhập bằng" className="break-all">{[member.email, member.phone ? formatPhone(member.phone) : null].filter(Boolean).join(" · ") || "—"}</td>
                    <td data-label="Vai">{[...member.roles.map((role) => ROLE_LABELS[role] ?? role), ...member.customRoles].join(", ")}</td>
                    <td data-label="Trạng thái"><Badge tone={member.accountStatus === "ACTIVE" ? "success" : "danger"}>{member.accountStatus === "ACTIVE" ? "Hoạt động" : "Đã khóa"}</Badge></td>
                    <td data-label="Vào gần nhất">{member.lastSignInAt ? formatDateTime(member.lastSignInAt) : "Chưa từng"}</td>
                    <td>{actions.length ? <RowMenu label={`Thao tác với ${member.displayName}`} items={actions} /> : null}</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      ) : null}
      {data && data.totalItems > data.size ? <Pager page={page} size={data.size} total={data.totalItems} unit="tài khoản" onPage={setPage} /> : null}

      {step?.kind === "view" ? (
        <Dialog size="wide" title={step.member.displayName} fullHref={`/platform/accounts/${step.member.userId}`} onClose={closeAndReload}>
          <AccountDetailView id={step.member.userId} />
        </Dialog>
      ) : null}
      {step?.kind === "account" ? (
        <ReasonConfirm
          title={`${ACTION_TEXT[step.action].title}: ${step.member.displayName}`}
          reasons={REASONS}
          onCancel={() => setStep(undefined)}
          onConfirm={async (reason) => {
            await runAccountAction(step.member.userId, step.action, reason);
            notify(ACTION_TEXT[step.action].done);
            closeAndReload();
          }}
        >
          {ACTION_TEXT[step.action].effect}
          {step.member.otherTenants && step.action !== "revoke-sessions" ? ` Tài khoản này còn thuộc ${step.member.otherTenants} trung tâm khác và cũng bị ảnh hưởng ở đó.` : ""}
        </ReasonConfirm>
      ) : null}
      {step?.kind === "link" ? <PasswordLinkDialog userId={step.member.userId} name={step.member.displayName} onClose={() => setStep(undefined)} /> : null}
      {step?.kind === "remove" ? (
        <Dialog variant="center" title={`Gỡ ${step.member.displayName} khỏi nhân sự`} onClose={() => setStep(undefined)}>
          <RemoveMember tenantId={tenant.id} member={step.member} onCancel={() => setStep(undefined)} onDone={() => { notify("Đã gỡ khỏi nhân sự."); closeAndReload(); }} />
        </Dialog>
      ) : null}
      {step?.kind === "add" ? (
        <Dialog title="Thêm tài khoản cho trung tâm" onClose={closeAndReload}>
          <AddMember tenantId={tenant.id} onClose={closeAndReload} />
        </Dialog>
      ) : null}
    </Card>
  );
}

function RemoveMember({ tenantId, member, onDone, onCancel }: { tenantId: string; member: TenantMember; onDone: () => void; onCancel: () => void }) {
  const [confirmation, setConfirmation] = useState(EMPTY_CONFIRMATION);
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsSubmitting(true);
    try {
      await removeTenantMember(tenantId, member.userId, toConfirmation(confirmation));
      onDone();
    } catch (failure) {
      setError(failure);
      setIsSubmitting(false);
    }
  }

  return (
    <form onSubmit={submit} aria-label="Gỡ khỏi nhân sự">
      <Alert tone="warning">{member.displayName} mất quyền nhân sự ở trung tâm này. Nếu cũng là phụ huynh thì vẫn xem được thông tin của con.</Alert>
      <IdentityFields id="remove-member" value={confirmation} onChange={setConfirmation} disabled={isSubmitting} />
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-3 flex gap-2">
        <Button type="submit" variant="danger" disabled={isSubmitting}>{isSubmitting ? "Đang gỡ…" : "Xác nhận gỡ"}</Button>
        <Button variant="secondary" disabled={isSubmitting} onClick={onCancel}>Hủy</Button>
      </div>
    </form>
  );
}

function AddMember({ tenantId, onClose }: { tenantId: string; onClose: () => void }) {
  const [identifier, setIdentifier] = useState("");
  const [displayName, setDisplayName] = useState("");
  const existing = useExistingAccount(identifier);
  const [roles, setRoles] = useState<string[]>([]);
  const [confirmation, setConfirmation] = useState(EMPTY_CONFIRMATION);
  const [result, setResult] = useState<{ passwordLink: PasswordLink | null }>();
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsSubmitting(true);
    try {
      setResult(await addTenantMember(tenantId, { identifier: identifier.trim(), displayName: displayName.trim() || undefined, ...existing.request, roles, confirmation: toConfirmation(confirmation) }));
    } catch (failure) {
      existing.note(failure);
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (result) {
    return (
      <div className="grid gap-3">
        <Alert tone="success">Đã thêm vào trung tâm.</Alert>
        {result.passwordLink ? <OneTimeLink link={result.passwordLink} name={displayName.trim() || identifier.trim()} /> : <p className="text-sm">Người này đã có tài khoản, đăng nhập bằng mật khẩu đang dùng.</p>}
        <div><Button onClick={onClose}>Xong</Button></div>
      </div>
    );
  }

  return (
    <form onSubmit={submit} aria-label="Thêm tài khoản">
      <Alert tone="warning">Người được thêm xem được dữ liệu của trung tâm theo vai, kể cả học viên. Chỉ thêm khi trung tâm yêu cầu.</Alert>
      <label htmlFor="member-identifier" className="mt-3 mb-1 block text-sm font-semibold">Email hoặc số điện thoại</label>
      <Input id="member-identifier" required maxLength={254} value={identifier} onChange={(event) => setIdentifier(event.target.value)} disabled={isSubmitting} />
      <label htmlFor="member-name" className="mt-3 mb-1 block text-sm font-semibold">Họ tên (nếu chưa có tài khoản)</label>
      <Input id="member-name" maxLength={200} value={displayName} onChange={(event) => setDisplayName(event.target.value)} disabled={isSubmitting} />
      <fieldset className="mt-3">
        <legend className="text-sm font-semibold">Vai</legend>
        <div className="mt-1 flex flex-wrap gap-4">
          {ADDABLE_ROLES.map((role) => (
            <label key={role} className="flex items-center gap-2 text-sm">
              <input type="checkbox" checked={roles.includes(role)} onChange={(event) => setRoles(event.target.checked ? [...roles, role] : roles.filter((item) => item !== role))} disabled={isSubmitting} />
              {ROLE_LABELS[role]}
            </label>
          ))}
        </div>
        {roles.includes("TEACHER") ? <p className="mt-1 text-xs text-muted">Giáo viên chỉ thấy lớp sau khi chủ trung tâm gắn tài khoản với hồ sơ giáo viên.</p> : null}
      </fieldset>
      {existing.field}
      <IdentityFields id="add-member" value={confirmation} onChange={setConfirmation} disabled={isSubmitting} />
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-3 flex gap-2">
        <Button type="submit" icon="done" disabled={isSubmitting || !roles.length}>{isSubmitting ? "Đang thêm…" : "Xác nhận thêm"}</Button>
        <Button variant="secondary" disabled={isSubmitting} onClick={onClose}>Hủy</Button>
      </div>
    </form>
  );
}
