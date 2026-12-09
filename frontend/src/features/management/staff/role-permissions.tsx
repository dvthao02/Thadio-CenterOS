"use client";

import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { PermissionMatrix, togglePermission } from "@/components/permission-matrix";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { RowMenu } from "@/components/ui/row-menu";
import { TENANT_PERMISSION_GROUPS } from "@/lib/tenant-permission-labels";
import { createCenterRole, deleteCenterRole, saveCenterRole, saveSystemRole } from "@/services/role-service";
import type { CenterRole, CenterRoleTable, RoleDataScope } from "@/types/role";

import { roleName, ROLE_SCOPE_LABELS } from "./staff-presenter";

const BASE = "branch.read";

type Action = { kind: "save" } | { kind: "create" } | { kind: "rename" | "delete"; role: CenterRole };

function isSame(selected: Set<string>, saved: string[]): boolean {
  return selected.size === saved.length && saved.every((code) => selected.has(code));
}

/** Bảng phân quyền của trung tâm. Chỉ chủ trung tâm mở được; vai Chủ không sửa được. */
export function RolePermissions({ tenantId, table, onChanged }: { tenantId: string; table: CenterRoleTable; onChanged: (table: CenterRoleTable) => void }) {
  const [drafts, setDrafts] = useState<Record<string, Set<string>>>({});
  const [action, setAction] = useState<Action>();
  const [name, setName] = useState("");
  const [scope, setScope] = useState<RoleDataScope>("ORGANIZATION");
  const [error, setError] = useState<unknown>();
  const [isBusy, setIsBusy] = useState(false);

  const itemsOf = (role: CenterRole) => (role.dataScope === "ASSIGNED_CLASSES" ? table.assignedClassItems : table.organizationItems);
  const selectedOf = (role: CenterRole) => drafts[role.key] ?? new Set(role.permissions);
  const changed = table.roles.filter((role) => drafts[role.key] && !isSame(drafts[role.key], role.permissions));
  const forget = (key: string) => setDrafts((current) => Object.fromEntries(Object.entries(current).filter(([item]) => item !== key)));

  function toggle(key: string, code: string, isChecked: boolean) {
    const role = table.roles.find((item) => item.key === key)!;
    setDrafts((current) => ({ ...current, [key]: togglePermission(current[key] ?? new Set(role.permissions), code, isChecked, itemsOf(role)) }));
  }

  function open(next: Action) {
    setName(next.kind === "rename" ? roleName(next.role) : "");
    setScope("ORGANIZATION");
    setError(undefined);
    setAction(next);
  }

  async function submitName(event: FormEvent) {
    event.preventDefault();
    if (action?.kind !== "create" && action?.kind !== "rename") return;
    setError(undefined);
    setIsBusy(true);
    try {
      onChanged(action.kind === "create"
        ? await createCenterRole(tenantId, name.trim(), scope)
        : await saveCenterRole(tenantId, action.role.key, name.trim(), action.role.permissions, action.role.version));
      setAction(undefined);
    } catch (failure) {
      setError(failure);
    } finally {
      setIsBusy(false);
    }
  }

  return (
    <div>
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-muted">Tích quyền cho từng vai trong trung tâm của bạn. Vai chỉ thấy lớp được giao không nhận được quyền về tiền.</p>
        <Button size="sm" icon="plus" onClick={() => open({ kind: "create" })}>Thêm vai</Button>
      </div>
      {changed.length ? (
        <div className="mb-3 flex flex-wrap items-center gap-3" role="status">
          <span className="text-sm font-semibold">Chưa lưu: {changed.map(roleName).join(", ")}</span>
          <Button size="sm" icon="save" onClick={() => open({ kind: "save" })}>Lưu thay đổi</Button>
          <Button size="sm" variant="secondary" onClick={() => setDrafts({})}>Bỏ thay đổi</Button>
        </div>
      ) : null}

      <PermissionMatrix
        caption="Quyền theo vai trong trung tâm"
        groups={TENANT_PERMISSION_GROUPS}
        base={BASE}
        onToggle={toggle}
        columns={table.roles.map((role) => ({
          key: role.key,
          label: roleName(role),
          hint: `${ROLE_SCOPE_LABELS[role.dataScope]} · ${role.memberCount} người`,
          isLocked: role.isLocked,
          selected: role.isLocked ? new Set(role.permissions) : selectedOf(role),
          allowed: new Set(itemsOf(role).map((item) => item.code)),
          actions: role.isLocked ? undefined : (
            <RowMenu
              label={`Thao tác với vai ${roleName(role)}`}
              items={role.isSystem
                ? [{ label: "Về mặc định", icon: "refresh", onSelect: () => setDrafts((current) => ({ ...current, [role.key]: new Set(role.defaultPermissions) })) }]
                : [{ label: "Đổi tên", icon: "edit", onSelect: () => open({ kind: "rename", role }) }, { label: "Xóa vai", icon: "trash", onSelect: () => open({ kind: "delete", role }) }]}
            />
          ),
        }))}
      />

      {action?.kind === "save" ? (
        <ConfirmDialog
          title="Lưu thay đổi quyền"
          confirmLabel="Lưu"
          onCancel={() => setAction(undefined)}
          onConfirm={async () => {
            // Lưu lần lượt từng vai: vai nào xong thì bỏ nháp, vai lỗi vẫn còn nháp để thử lại.
            for (const role of changed) {
              const permissions = [...selectedOf(role)];
              onChanged(role.isSystem
                ? await saveSystemRole(tenantId, role.key, permissions, role.version)
                : await saveCenterRole(tenantId, role.key, roleName(role), permissions, role.version));
              forget(role.key);
            }
            setAction(undefined);
          }}
        >
          Quyền mới có hiệu lực ngay với {changed.reduce((total, role) => total + role.memberCount, 0)} người đang giữ vai: {changed.map(roleName).join(", ")}.
        </ConfirmDialog>
      ) : null}

      {action?.kind === "delete" ? (
        <ConfirmDialog
          title={`Xóa vai ${roleName(action.role)}`}
          confirmLabel="Xóa vai"
          tone="danger"
          onCancel={() => setAction(undefined)}
          onConfirm={async () => {
            onChanged(await deleteCenterRole(tenantId, action.role.key));
            forget(action.role.key);
            setAction(undefined);
          }}
        >
          Chỉ xóa được vai không còn ai giữ.
        </ConfirmDialog>
      ) : null}

      {action?.kind === "create" || action?.kind === "rename" ? (
        <Dialog variant="center" title={action.kind === "create" ? "Thêm vai" : "Đổi tên vai"} onClose={() => { if (!isBusy) setAction(undefined); }}>
          <form onSubmit={submitName}>
            <label htmlFor="center-role-name" className="mb-1 block text-sm font-semibold">Tên vai</label>
            <Input id="center-role-name" required maxLength={60} value={name} onChange={(event) => setName(event.target.value)} />
            {action.kind === "create" ? (
              <fieldset className="mt-3 text-sm">
                <legend className="font-semibold">Người giữ vai này thấy gì (không đổi được sau khi tạo)</legend>
                {(["ORGANIZATION", "ASSIGNED_CLASSES"] as const).map((value) => (
                  <label key={value} className="mr-4 inline-flex min-h-11 items-center gap-2">
                    <input type="radio" name="role-scope" checked={scope === value} onChange={() => setScope(value)} />
                    {ROLE_SCOPE_LABELS[value]}
                  </label>
                ))}
              </fieldset>
            ) : null}
            {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
            <div className="mt-4 flex flex-wrap gap-3">
              <Button type="submit" icon="done" disabled={isBusy}>{action.kind === "create" ? "Thêm vai" : "Đổi tên"}</Button>
              <Button variant="secondary" disabled={isBusy} onClick={() => setAction(undefined)}>Không</Button>
            </div>
          </form>
        </Dialog>
      ) : null}
    </div>
  );
}
