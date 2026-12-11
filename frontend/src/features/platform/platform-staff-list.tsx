"use client";

import Link from "next/link";
import { useState } from "react";

import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, IconButton } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { useToast } from "@/components/ui/toast";
import { addPlatformStaff, assignPlatformStaff } from "@/services/role-service";
import type { PlatformAccessTable, PlatformStaff } from "@/types/role";
import type { PasswordLink } from "@/types/tenant";

import { AccountDetailView } from "./account-detail-view";
import { ConfirmedDialog } from "./confirmed-dialog";
import { OneTimeLink } from "@/components/one-time-link";

type Action = { kind: "add" } | { kind: "roles" | "remove"; staff: PlatformStaff };

export function PlatformStaffList({ table, onChanged, onCreateRole }: { table: PlatformAccessTable; onChanged: (table: PlatformAccessTable) => void; onCreateRole: () => void }) {
  const notify = useToast();
  const [action, setAction] = useState<Action>();
  const [viewing, setViewing] = useState<PlatformStaff>();
  const [identifier, setIdentifier] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [roleIds, setRoleIds] = useState<string[]>([]);
  const [link, setLink] = useState<{ link: PasswordLink; name: string }>();

  const nameOf = (id: string) => table.roles.find((role) => role.id === id)?.name ?? id;

  function open(next: Action) {
    setIdentifier("");
    setDisplayName("");
    setRoleIds(next.kind === "roles" ? next.staff.roleIds : []);
    setAction(next);
  }

  function done(next: PlatformAccessTable, message: string) {
    onChanged(next);
    setAction(undefined);
    notify(message);
  }

  const roleChecks = (
    <fieldset className="mt-3">
      <legend className="mb-1 text-sm font-semibold">Vai</legend>
      {table.roles.map((role) => (
        <label key={role.id} className="mr-4 inline-flex min-h-11 items-center gap-2">
          <input
            type="checkbox"
            className="h-5 w-5"
            checked={roleIds.includes(role.id)}
            onChange={(event) => setRoleIds((current) => (event.target.checked ? [...current, role.id] : current.filter((id) => id !== role.id)))}
          />
          {role.name}
        </label>
      ))}
    </fieldset>
  );

  return (
    <div className="mt-3">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-muted">Người toàn quyền được thêm hoặc gỡ ở trang <Link className="ui-link" href="/platform/accounts">Tài khoản</Link>.</p>
        {table.roles.length ? <Button size="sm" icon="userPlus" onClick={() => open({ kind: "add" })}>Thêm nhân viên</Button> : null}
      </div>
      {!table.roles.length ? (
        <Alert className="mb-3">
          Nhân viên phải có vai để biết được làm gì. Tạo một vai trước, ví dụ “Chăm sóc khách”.
          <div className="mt-2"><Button size="sm" icon="plus" onClick={onCreateRole}>Tạo vai</Button></div>
        </Alert>
      ) : null}
      {link ? <Alert tone="success" className="mb-3">Đã tạo tài khoản cho {link.name}. Gửi link dưới đây để họ tự đặt mật khẩu.<OneTimeLink link={link.link} name={link.name} /></Alert> : null}

      <div className="ui-table-wrap">
        <table className="ui-table">
          <thead><tr><th>Người</th><th>Vai</th><th>Thao tác</th></tr></thead>
          <tbody>
            {table.staff.map((staff) => (
              <tr key={staff.userId} className="ui-row-open" onClick={rowOpen(() => setViewing(staff))}>
                <td>
                  <DrawerLink className="ui-link font-semibold" href={`/platform/accounts/${staff.userId}`} onOpen={() => setViewing(staff)}>{staff.displayName}</DrawerLink>
                  <span className="block break-all text-muted">{[staff.email, staff.phone].filter(Boolean).join(" · ")}</span>
                  {staff.status === "DISABLED" ? <Badge tone="danger">Đã khóa</Badge> : null}
                </td>
                <td>{staff.isFullAdmin ? <Badge tone="info">Toàn quyền</Badge> : staff.roleIds.map(nameOf).join(", ")}</td>
                <td>
                  {staff.isFullAdmin ? null : (
                    <div className="flex flex-wrap gap-1">
                      <IconButton icon="edit" label="Đổi vai" onClick={() => open({ kind: "roles", staff })} />
                      <IconButton icon="userMinus" label="Gỡ" onClick={() => open({ kind: "remove", staff })} />
                    </div>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {viewing ? (
        <Dialog size="wide" title={viewing.displayName} fullHref={`/platform/accounts/${viewing.userId}`} onClose={() => setViewing(undefined)}>
          <AccountDetailView id={viewing.userId} />
        </Dialog>
      ) : null}

      {action?.kind === "add" ? (
        <ConfirmedDialog
          title="Thêm nhân viên ClassOS"
          confirmLabel="Thêm"
          onClose={() => setAction(undefined)}
          onConfirm={async (confirmation) => {
            const name = displayName.trim();
            const added = await addPlatformStaff({ identifier: identifier.trim(), displayName: name || undefined, roleIds, confirmation });
            setLink(added.passwordLink ? { link: added.passwordLink, name: name || identifier.trim() } : undefined);
            done(added.overview, "Đã thêm nhân viên.");
          }}
        >
          Người này vào được Admin Portal với các quyền của vai. Dùng email riêng, không dùng tài khoản đang thuộc một trung tâm.
          <div className="mt-3 grid gap-3 sm:grid-cols-2">
            <div>
              <label htmlFor="staff-identifier" className="mb-1 block font-semibold">Email hoặc số điện thoại</label>
              <Input id="staff-identifier" required maxLength={254} value={identifier} onChange={(event) => setIdentifier(event.target.value)} />
            </div>
            <div>
              <label htmlFor="staff-name" className="mb-1 block font-semibold">Tên (nếu chưa có tài khoản)</label>
              <Input id="staff-name" maxLength={200} value={displayName} onChange={(event) => setDisplayName(event.target.value)} />
            </div>
          </div>
          {roleChecks}
        </ConfirmedDialog>
      ) : null}

      {action?.kind === "roles" ? (
        <ConfirmedDialog
          title={`Đổi vai: ${action.staff.displayName}`}
          confirmLabel="Lưu vai"
          onClose={() => setAction(undefined)}
          onConfirm={async (confirmation) => done(await assignPlatformStaff(action.staff.userId, roleIds, confirmation), "Đã đổi vai.")}
        >
          Bỏ hết vai nghĩa là người này không vào được Admin Portal nữa.
          {roleChecks}
        </ConfirmedDialog>
      ) : null}

      {action?.kind === "remove" ? (
        <ConfirmedDialog
          title={`Gỡ nhân viên: ${action.staff.displayName}`}
          confirmLabel="Gỡ"
          tone="danger"
          onClose={() => setAction(undefined)}
          onConfirm={async (confirmation) => done(await assignPlatformStaff(action.staff.userId, [], confirmation), "Đã gỡ nhân viên.")}
        >
          Người này bị đăng xuất ngay và không vào được Admin Portal nữa. Tài khoản vẫn còn.
        </ConfirmedDialog>
      ) : null}
    </div>
  );
}
