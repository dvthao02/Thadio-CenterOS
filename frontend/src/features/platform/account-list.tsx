"use client";

import { useCallback, useEffect, useState } from "react";

import { useGuardedUser } from "@/components/current-user-context";
import { ErrorNotice } from "@/components/error-notice";
import { Dialog } from "@/components/ui/dialog";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Pager } from "@/components/ui/pager";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { useToast } from "@/components/ui/toast";
import { listAccounts, runAccountAction } from "@/services/account-service";
import type { AccountListItem, AccountStatus } from "@/types/account";
import type { PageResponse } from "@/types/api";
import { PLATFORM_ACCESS_MANAGE, PLATFORM_USER_MANAGE, PLATFORM_USER_READ } from "@/types/auth";
import type { ReasonCode } from "@/types/tenant";

import { AccountDetailView } from "./account-detail-view";
import { NewAccountForm } from "./new-account-form";
import { usePlatformPermission } from "./platform-access";
import { ReasonConfirm } from "./reason-confirm";

const ROW_ACTIONS = {
  disable: { label: "Khóa", icon: "lock", effect: "Người này bị đăng xuất ngay và không đăng nhập được cho tới khi mở lại." },
  enable: { label: "Mở khóa", icon: "unlock", effect: "Người này đăng nhập lại được bằng mật khẩu cũ." },
  "revoke-sessions": { label: "Đăng xuất", icon: "logout", effect: "Mọi phiên đang mở bị thu hồi. Mật khẩu không đổi." },
} as const;

const ACCOUNT_REASONS: { value: ReasonCode; label: string }[] = [
  { value: "REQUESTED_BY_OWNER", label: "Theo yêu cầu của chủ tài khoản" },
  { value: "POLICY_VIOLATION", label: "Vi phạm chính sách" },
  { value: "OTHER", label: "Lý do khác (ví dụ nghi bị lộ)" },
];

export function AccountList() {
  const canView = usePlatformPermission(PLATFORM_USER_READ);
  const canAct = usePlatformPermission(PLATFORM_USER_MANAGE);
  const canAccess = usePlatformPermission(PLATFORM_ACCESS_MANAGE);
  const currentUser = useGuardedUser();
  const notify = useToast();
  const [creating, setCreating] = useState<"user" | "admin">();
  const [acting, setActing] = useState<{ account: AccountListItem; action: keyof typeof ROW_ACTIONS }>();
  const [viewing, setViewing] = useState<AccountListItem>();
  const [status, setStatus] = useState<AccountStatus | "">("");
  const [draft, setDraft] = useState("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<AccountListItem>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      setResult(await listAccounts({ status, q: query, page, size: 20 }));
    } catch (reason) {
      setError(reason);
    } finally {
      setIsLoading(false);
    }
  }, [page, query, status]);

  useEffect(() => {
    if (!canView) return;
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  if (!canView) return <Alert>Tài khoản không có quyền quản lý người dùng.</Alert>;

  return (
    <div>
      <PageHeader
        title="Tài khoản"
        meta={result ? `${result.totalItems} tài khoản` : undefined}
        actions={(
          <div className="flex gap-2">
            {canAct ? <Button size="sm" icon="plus" onClick={() => setCreating("user")}>Tạo tài khoản</Button> : null}
            {canAccess ? <Button size="sm" variant="secondary" icon="shield" onClick={() => setCreating("admin")}>Thêm quản trị</Button> : null}
          </div>
        )}
      />

      {creating ? (
        <Dialog title={creating === "admin" ? "Thêm quản trị" : "Tạo tài khoản"} onClose={() => setCreating(undefined)}>
          <NewAccountForm key={creating} isAdmin={creating === "admin"} onDone={() => void load()} />
        </Dialog>
      ) : null}

      <Card className="grid gap-3 p-3 md:grid-cols-[1fr_auto]">
        <form
          role="search"
          onSubmit={(event) => {
            event.preventDefault();
            setQuery(draft.trim());
            setPage(0);
          }}
        >
          <label htmlFor="account-query" className="block text-sm font-semibold">Tìm tài khoản</label>
          <div className="mt-1 flex gap-2">
            <Input id="account-query" type="search" maxLength={100} placeholder="Tên, email, số điện thoại" value={draft} onChange={(event) => setDraft(event.target.value)} />
            <IconButton type="submit" icon="search" label="Tìm" variant="secondary" size="md" />
          </div>
        </form>
        <div>
          <label htmlFor="account-status" className="block text-sm font-semibold">Trạng thái</label>
          <select id="account-status" className="mt-1 w-full md:w-52" value={status} onChange={(event) => { setStatus(event.target.value as AccountStatus | ""); setPage(0); }}>
            <option value="">Tất cả</option>
            <option value="ACTIVE">Hoạt động</option>
            <option value="DISABLED">Đã khóa</option>
          </select>
        </div>
      </Card>

      {viewing ? (
        <Dialog size="wide" title={viewing.displayName} fullHref={`/platform/accounts/${viewing.id}`} onClose={() => { setViewing(undefined); void load(); }}>
          <AccountDetailView id={viewing.id} />
        </Dialog>
      ) : null}

      {acting ? (
        <ReasonConfirm
          key={`${acting.account.id}-${acting.action}`}
          title={`${ROW_ACTIONS[acting.action].label}: ${acting.account.displayName}`}
          reasons={ACCOUNT_REASONS}
          onCancel={() => setActing(undefined)}
          onConfirm={async (reason) => {
            await runAccountAction(acting.account.id, acting.action, reason);
            notify(`${ROW_ACTIONS[acting.action].label} ${acting.account.displayName}: đã xong.`);
            setActing(undefined);
            await load();
          }}
        >
          {ROW_ACTIONS[acting.action].effect}
        </ReasonConfirm>
      ) : null}

      <div className="mt-5" aria-live="polite">
        {isLoading && !result ? <Spinner label="Đang tải danh sách tài khoản" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Không có tài khoản nào phù hợp.</Alert> : null}
      </div>

      {!error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table">
              <thead>
                <tr><th>Người dùng</th><th>Trạng thái</th><th>Trung tâm</th><th>Đăng nhập gần nhất</th><th>Thao tác</th></tr>
              </thead>
              <tbody>
                {result.items.map((account) => (
                  <tr key={account.id} className="ui-row-open" onClick={rowOpen(() => setViewing(account))}>
                    <td>
                      <DrawerLink className="ui-link font-semibold" href={`/platform/accounts/${account.id}`} onOpen={() => setViewing(account)}>{account.displayName}</DrawerLink>
                      <span className="block break-all text-muted">{[account.email, account.phone].filter(Boolean).join(" · ")}</span>
                    </td>
                    <td>
                      <Badge tone={account.status === "ACTIVE" ? "success" : "danger"}>{account.status === "ACTIVE" ? "Hoạt động" : "Đã khóa"}</Badge>
                      {account.hasPlatformRole ? <span className="ml-1"><Badge tone="info">{account.isFullAdmin ? "Quản trị" : "Nhân viên ClassOS"}</Badge></span> : null}
                    </td>
                    <td>{account.tenantCount}</td>
                    <td>{account.lastSignInAt ? formatDateTime(account.lastSignInAt) : "Chưa từng"}</td>
                    <td>
                      {account.id === currentUser?.id ? <span className="text-sm text-muted">Bạn</span> : !canAct || (account.hasPlatformRole && !canAccess) ? null : (
                        <div className="flex flex-wrap gap-1">
                          {(account.status === "ACTIVE" ? ["disable", "revoke-sessions"] as const : ["enable"] as const).map((action) => (
                            <IconButton key={action} icon={ROW_ACTIONS[action].icon} label={ROW_ACTIONS[action].label} onClick={() => setActing({ account, action })} />
                          ))}
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={page} size={result.size} total={result.totalItems} unit="tài khoản" onPage={setPage} />
        </>
      ) : null}
    </div>
  );
}
