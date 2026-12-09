"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { PermissionMatrix, togglePermission } from "@/components/permission-matrix";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { PageHeader } from "@/components/ui/page-header";
import { RowMenu } from "@/components/ui/row-menu";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
import { useToast } from "@/components/ui/toast";
import { createStaffRole, deleteStaffRole, getPlatformAccessTable, saveStaffRoles } from "@/services/role-service";
import { PLATFORM_ACCESS_MANAGE } from "@/types/auth";
import type { PlatformAccessTable, StaffRoleDefinition } from "@/types/role";

import { ConfirmedDialog, RoleNameField } from "./confirmed-dialog";
import { PLATFORM_PERMISSION_GROUPS } from "./permission-labels";
import { usePlatformPermission } from "./platform-access";
import { PlatformStaffList } from "./platform-staff-list";

type Action = { kind: "save" } | { kind: "create" } | { kind: "rename" | "delete"; role: StaffRoleDefinition };

function isSame(selected: Set<string>, saved: string[]): boolean {
  return selected.size === saved.length && saved.every((code) => selected.has(code));
}

/** Bảng phân quyền của nhân viên ClassOS. Quyền trong từng trung tâm do chủ trung tâm tích ở cổng quản lý. */
export function AccessControl() {
  const canManage = usePlatformPermission(PLATFORM_ACCESS_MANAGE);
  const notify = useToast();
  const [tab, setTab] = useState<"roles" | "staff">("roles");
  const [table, setTable] = useState<PlatformAccessTable>();
  const [drafts, setDrafts] = useState<Record<string, Set<string>>>({});
  const [action, setAction] = useState<Action>();
  const [name, setName] = useState("");
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    if (!canManage) return;
    getPlatformAccessTable().then(setTable).catch(setError);
  }, [canManage]);

  if (!canManage) return <Alert>Chỉ người có toàn quyền mới xem và sửa được phân quyền.</Alert>;

  const selectedOf = (role: StaffRoleDefinition) => drafts[role.id] ?? new Set(role.permissions);
  const changed = table?.roles.filter((role) => drafts[role.id] && !isSame(drafts[role.id], role.permissions)) ?? [];
  const allCodes = new Set(table?.items.map((item) => item.code));

  function toggle(roleId: string, code: string, isChecked: boolean) {
    const role = table!.roles.find((item) => item.id === roleId)!;
    setDrafts((current) => ({ ...current, [roleId]: togglePermission(current[roleId] ?? new Set(role.permissions), code, isChecked, table!.items) }));
  }

  function open(next: Action) {
    setName(next.kind === "rename" ? next.role.name : "");
    setAction(next);
  }

  function done(next: PlatformAccessTable, message: string) {
    setTable(next);
    setAction(undefined);
    notify(message);
  }

  return (
    <div>
      <PageHeader title="Phân quyền" meta="Nhân viên ClassOS" actions={table ? <Button size="sm" icon="plus" onClick={() => open({ kind: "create" })}>Thêm vai</Button> : undefined} />
      <Tabs label="Phân quyền" items={[{ id: "roles", label: "Quyền theo vai" }, { id: "staff", label: "Nhân viên" }]} active={tab} onChange={setTab} />
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!table && !error ? <div className="mt-3"><Spinner label="Đang tải phân quyền" /></div> : null}

      {table && tab === "roles" ? (
        <div className="mt-3">
          <p className="mb-3 text-sm text-muted">
            Bảng này chỉ áp dụng cho người của ClassOS. Không quyền nào ở đây mở được hồ sơ học viên hay học phí; quyền trong trung tâm do chủ trung tâm tích riêng.
          </p>
          {changed.length ? (
            <div className="mb-3 flex flex-wrap items-center gap-3" role="status">
              <span className="text-sm font-semibold">Chưa lưu: {changed.map((role) => role.name).join(", ")}</span>
              <Button size="sm" icon="save" onClick={() => open({ kind: "save" })}>Lưu thay đổi</Button>
              <Button size="sm" variant="secondary" onClick={() => setDrafts({})}>Bỏ thay đổi</Button>
            </div>
          ) : null}
          <PermissionMatrix
            caption="Quyền của nhân viên ClassOS"
            groups={PLATFORM_PERMISSION_GROUPS}
            base={table.basePermission}
            onToggle={toggle}
            columns={[
              { key: "full", label: "Toàn quyền", hint: "Không sửa được", isLocked: true, selected: new Set([...allCodes, "platform.access.manage"]) },
              ...table.roles.map((role) => ({
                key: role.id,
                label: role.name,
                hint: `${role.memberCount} người`,
                selected: selectedOf(role),
                allowed: allCodes,
                actions: <RowMenu label={`Thao tác với vai ${role.name}`} items={[{ label: "Đổi tên", icon: "edit", onSelect: () => open({ kind: "rename", role }) }, { label: "Xóa vai", icon: "trash", onSelect: () => open({ kind: "delete", role }) }]} />,
              })),
            ]}
          />
          {!table.roles.length ? <Alert className="mt-3">Chưa có vai nào ngoài Toàn quyền. Bấm “Thêm vai” (ví dụ Chăm sóc khách hàng, Kế toán ClassOS) rồi tích quyền.</Alert> : null}
        </div>
      ) : null}

      {table && tab === "staff" ? <PlatformStaffList table={table} onChanged={setTable} onCreateRole={() => open({ kind: "create" })} /> : null}

      {table && action?.kind === "save" ? (
        <ConfirmedDialog
          title="Lưu thay đổi quyền"
          confirmLabel="Lưu"
          onClose={() => setAction(undefined)}
          onConfirm={async (confirmation) => {
            const next = await saveStaffRoles(changed.map((role) => ({ id: role.id, name: role.name, permissions: [...selectedOf(role)], version: role.version })), confirmation);
            setDrafts({});
            done(next, "Đã lưu quyền.");
          }}
        >
          Quyền mới có hiệu lực ngay với {changed.reduce((total, role) => total + role.memberCount, 0)} người đang giữ vai: {changed.map((role) => role.name).join(", ")}.
        </ConfirmedDialog>
      ) : null}

      {action?.kind === "create" ? (
        <ConfirmedDialog
          title="Thêm vai"
          confirmLabel="Thêm vai"
          onClose={() => setAction(undefined)}
          onConfirm={async (confirmation) => {
            done(await createStaffRole(name.trim(), confirmation), "Đã thêm vai. Tích quyền rồi lưu.");
            setTab("roles");
          }}
        >
          Vai mới chỉ xem được danh sách trung tâm cho tới khi bạn tích thêm quyền.
          <RoleNameField value={name} onChange={setName} />
        </ConfirmedDialog>
      ) : null}

      {action?.kind === "rename" ? (
        <ConfirmedDialog
          title={`Đổi tên vai ${action.role.name}`}
          confirmLabel="Đổi tên"
          onClose={() => setAction(undefined)}
          onConfirm={async (confirmation) => done(await saveStaffRoles([{ id: action.role.id, name: name.trim(), permissions: action.role.permissions, version: action.role.version }], confirmation), "Đã đổi tên vai.")}
        >
          Quyền của vai giữ nguyên.
          <RoleNameField value={name} onChange={setName} />
        </ConfirmedDialog>
      ) : null}

      {action?.kind === "delete" ? (
        <ConfirmedDialog
          title={`Xóa vai ${action.role.name}`}
          confirmLabel="Xóa vai"
          tone="danger"
          onClose={() => setAction(undefined)}
          onConfirm={async (confirmation) => {
            const next = await deleteStaffRole(action.role.id, confirmation);
            setDrafts((current) => Object.fromEntries(Object.entries(current).filter(([id]) => id !== action.role.id)));
            done(next, "Đã xóa vai.");
          }}
        >
          Chỉ xóa được vai không còn ai giữ.
        </ConfirmedDialog>
      ) : null}
    </div>
  );
}
