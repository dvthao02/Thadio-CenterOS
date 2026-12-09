"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { getSelectedTenantId } from "@/lib/selected-organization";
import {
  addStaffMember,
  changeTeacherProfileStatus,
  createTeacherProfile,
  listStaffMembers,
  listTeacherProfiles,
  revokeStaffMember,
  updateStaffMemberRoles,
  updateStaffMemberTeacher,
} from "@/services/staff-service";
import { getCenterRoles } from "@/services/role-service";
import type { CenterRole, CenterRoleTable } from "@/types/role";
import type { StaffMember, StaffRole, Teacher } from "@/types/staff";

import { RolePermissions } from "./role-permissions";
import { getStaffActionMessage, roleName, STAFF_ROLES, STAFF_ROLE_LABELS, STAFF_STATUS_LABELS, TEACHER_STATUS_LABELS } from "./staff-presenter";

/** Người giám hộ (role GUARDIAN) cũng là thành viên của tổ chức nhưng được quản lý ở trang học viên, không phải nhân sự. */
function staffOnly(members: StaffMember[]): StaffMember[] {
  return members.filter((member) => member.customRoles.length > 0 || member.roles.some((role) => (role as string) !== "GUARDIAN"));
}

/** Ô tích dùng chung một danh sách khóa: mã vai có sẵn hoặc id vai tự thêm. Khi gửi thì tách hai loại. */
function splitRoles(keys: string[]): { roles: StaffRole[]; customRoleIds: string[] } {
  const isSystem = (key: string) => key === "GUARDIAN" || (STAFF_ROLES as string[]).includes(key);
  return { roles: keys.filter(isSystem) as StaffRole[], customRoleIds: keys.filter((key) => !isSystem(key)) };
}

const selectClass = "w-full";

function RoleCheckboxes({ idPrefix, value, customRoles, onChange, disabled }: { idPrefix: string; value: string[]; customRoles: CenterRole[]; onChange: (roles: string[]) => void; disabled?: boolean }) {
  const options = [...STAFF_ROLES.map((role) => ({ key: role as string, label: STAFF_ROLE_LABELS[role] })), ...customRoles.map((role) => ({ key: role.key, label: roleName(role) }))];
  return (
    <fieldset className="flex flex-wrap gap-3" disabled={disabled}>
      <legend className="sr-only">Vai trò</legend>
      {options.map(({ key, label }) => (
        <label key={key} htmlFor={`${idPrefix}-${key}`} className="inline-flex min-h-11 items-center gap-2 text-sm">
          <input id={`${idPrefix}-${key}`} type="checkbox" className="h-5 w-5" checked={value.includes(key)} onChange={(event) => onChange(event.target.checked ? [...value, key] : value.filter((item) => item !== key))} />
          {label}
        </label>
      ))}
    </fieldset>
  );
}

export function StaffScreen() {
  const { membership } = useSelectedMembership();
  const canManageMembers = membership?.permissions.includes("membership.manage") ?? false;
  const canManageTeachers = membership?.permissions.includes("teacher.manage") ?? false;
  const [tenantId, setTenantId] = useState("");
  const [members, setMembers] = useState<StaffMember[]>([]);
  const [teachers, setTeachers] = useState<Teacher[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isBusy, setIsBusy] = useState(false);
  const [loadError, setLoadError] = useState<unknown>();
  const [actionError, setActionError] = useState<string>();
  const [message, setMessage] = useState("");
  const [editing, setEditing] = useState<StaffMember>();
  const [adding, setAdding] = useState<"member" | "teacher">();
  const [revoking, setRevoking] = useState<StaffMember>();
  const [editRoles, setEditRoles] = useState<string[]>([]);
  const [tab, setTab] = useState<"members" | "permissions">("members");
  const [roleTable, setRoleTable] = useState<CenterRoleTable>();
  const [roleError, setRoleError] = useState<unknown>();
  // Form thêm nhân sự. Mật khẩu chỉ nằm trong state của form và bị xóa ngay sau khi gửi.
  const [identifier, setIdentifier] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [initialPassword, setInitialPassword] = useState("");
  const [roles, setRoles] = useState<string[]>(["TEACHER"]);
  const [teacherId, setTeacherId] = useState("");
  const [teacherName, setTeacherName] = useState("");
  const [teacherPhone, setTeacherPhone] = useState("");

  const reload = useCallback(async (tenant: string) => {
    const [memberList, teacherPage] = await Promise.all([
      listStaffMembers(tenant),
      listTeacherProfiles(tenant, "").catch(() => ({ items: [] as Teacher[], page: 0, size: 0, totalItems: 0 })),
    ]);
    setMembers(memberList);
    setTeachers(teacherPage.items);
  }, []);

  useEffect(() => {
    const timer = setTimeout(() => {
      const selected = getSelectedTenantId();
      if (!selected) { setIsLoading(false); return; }
      setTenantId(selected);
      reload(selected).catch(setLoadError).finally(() => setIsLoading(false));
    }, 0);
    return () => clearTimeout(timer);
  }, [reload]);

  // Tải lại sau mỗi thay đổi nhân sự để số người giữ từng vai luôn đúng.
  useEffect(() => {
    if (!canManageMembers || !tenantId) return;
    getCenterRoles(tenantId).then(setRoleTable).catch(setRoleError);
  }, [canManageMembers, tenantId, members]);

  const customRoles = roleTable?.roles.filter((role) => !role.isSystem) ?? [];
  /** Vai chỉ thấy lớp được giao cần gắn hồ sơ giáo viên để biết là lớp nào. */
  const usesTeacherProfile = (keys: string[]) => keys.includes("TEACHER") || customRoles.some((role) => role.dataScope === "ASSIGNED_CLASSES" && keys.includes(role.key));

  async function run(action: () => Promise<unknown>, success: string): Promise<boolean> {
    setIsBusy(true); setActionError(undefined); setMessage("");
    try { await action(); await reload(tenantId); setMessage(success); return true; }
    catch (error) { setActionError(getStaffActionMessage(error)); return false; }
    finally { setIsBusy(false); }
  }

  function openAdd(kind: "member" | "teacher") {
    setActionError(undefined); setMessage(""); setTeacherName(""); setTeacherPhone("");
    setAdding(kind);
  }

  /** Đóng ngăn thì bỏ luôn mật khẩu đang gõ dở. */
  function closeLayer() {
    setAdding(undefined); setEditing(undefined); setInitialPassword(""); setActionError(undefined);
  }

  async function submitMember(event: FormEvent) {
    event.preventDefault();
    const ok = await run(async () => {
      let linkId = teacherId || undefined;
      if (usesTeacherProfile(roles) && !linkId && teacherName.trim()) {
        linkId = (await createTeacherProfile(tenantId, { fullName: teacherName.trim(), phone: teacherPhone.trim() || undefined })).id;
      }
      const chosen = splitRoles(roles);
      await addStaffMember(tenantId, {
        identifier: identifier.trim(), roles: chosen.roles, customRoleIds: chosen.customRoleIds.length ? chosen.customRoleIds : undefined,
        teacherId: usesTeacherProfile(roles) ? linkId : undefined,
        displayName: displayName.trim() || undefined, initialPassword: initialPassword || undefined,
      });
    }, "Đã thêm nhân sự. Hãy trao mật khẩu khởi tạo (nếu có) riêng cho họ và nhắc đổi ngay sau khi đăng nhập.");
    setInitialPassword("");
    if (ok) { setIdentifier(""); setDisplayName(""); setTeacherId(""); setTeacherName(""); setTeacherPhone(""); setAdding(undefined); }
  }

  async function submitTeacher(event: FormEvent) {
    event.preventDefault();
    const ok = await run(() => createTeacherProfile(tenantId, { fullName: teacherName.trim(), phone: teacherPhone.trim() || undefined }), "Đã tạo hồ sơ giáo viên.");
    if (ok) { setTeacherName(""); setTeacherPhone(""); setAdding(undefined); }
  }

  if (isLoading) return <Spinner label="Đang tải nhân sự" />;
  if (loadError) return <ErrorNotice error={loadError} />;
  if (!canManageMembers && !canManageTeachers) return <Alert>Chỉ chủ tổ chức mới quản lý nhân sự.</Alert>;
  const activeTeachers = teachers.filter((teacher) => teacher.status === "ACTIVE");

  return (
    <div className="space-y-3">
      <PageHeader
        title="Nhân sự"
        actions={tab === "members" ? (
          <>
            {canManageTeachers ? <Button variant="secondary" size="sm" icon="plus" onClick={() => openAdd("teacher")}>Tạo hồ sơ giáo viên</Button> : null}
            {canManageMembers ? <Button size="sm" icon="userPlus" onClick={() => openAdd("member")}>Thêm thành viên</Button> : null}
          </>
        ) : undefined}
      />
      {canManageMembers ? <Tabs label="Nhân sự" items={[{ id: "members", label: "Nhân sự" }, { id: "permissions", label: "Phân quyền" }]} active={tab} onChange={setTab} /> : null}
      {roleError ? <ErrorNotice error={roleError} /> : null}
      {canManageMembers ? (
        <div hidden={tab !== "permissions"}>
          {roleTable ? <RolePermissions tenantId={tenantId} table={roleTable} onChanged={setRoleTable} /> : roleError ? null : <Spinner label="Đang tải phân quyền" />}
        </div>
      ) : null}
      <div className="space-y-3" hidden={tab !== "members"}>
      <p className="text-muted">Thêm giáo viên, kế toán, quản lý và cấp quyền đăng nhập. Phụ huynh được cấp tài khoản ở trang chi tiết học viên.</p>
      {actionError && !adding && !editing ? <Alert tone="danger">{actionError}</Alert> : null}
      {message ? <Alert tone="success">{message}</Alert> : null}

      {canManageMembers ? (
        <Card className="p-4">
          <h2>Thành viên</h2>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table ui-table--stack min-[681px]:min-w-[640px]">
              <caption className="sr-only">Danh sách nhân sự của tổ chức</caption>
              <thead><tr><th>Tên</th><th>Email / SĐT</th><th>Vai trò</th><th>Hồ sơ giáo viên</th><th><span className="sr-only">Thao tác</span></th></tr></thead>
              <tbody>
                {staffOnly(members).map((member) => (
                  <tr key={member.userId}>
                    <td className="font-semibold" data-label="Tên"><div>{member.displayName}<div className="text-xs font-normal text-muted">{STAFF_STATUS_LABELS[member.status]}</div></div></td>
                    <td data-label="Email / SĐT">{member.email ?? member.phone ?? "—"}</td>
                    <td data-label="Vai trò">
                      {[...member.roles.map((role) => STAFF_ROLE_LABELS[role]), ...member.customRoles.map((role) => role.name)].filter(Boolean).join(", ")}
                    </td>
                    <td data-label="Hồ sơ giáo viên">
                      {member.status === "ACTIVE" && (member.roles.includes("TEACHER") || member.customRoles.some((role) => role.dataScope === "ASSIGNED_CLASSES")) ? (
                        <select aria-label={`Hồ sơ giáo viên của ${member.displayName}`} className={selectClass} value={member.teacherId ?? ""} disabled={isBusy}
                          onChange={(event) => void run(() => updateStaffMemberTeacher(tenantId, member.userId, event.target.value || null), "Đã cập nhật liên kết hồ sơ giáo viên.")}>
                          <option value="">Chưa gắn</option>
                          {activeTeachers.map((teacher) => <option key={teacher.id} value={teacher.id}>{teacher.fullName}</option>)}
                        </select>
                      ) : member.teacherName ?? "—"}
                    </td>
                    <td>
                      {member.status === "ACTIVE" ? (
                        <div className="flex justify-end gap-1">
                          <IconButton icon="edit" label="Đổi vai trò" disabled={isBusy} onClick={() => { setActionError(undefined); setEditing(member); setEditRoles([...member.roles, ...member.customRoles.map((role) => role.id)]); }} />
                          <IconButton icon="userMinus" label="Thu hồi" variant="danger" disabled={isBusy} onClick={() => setRevoking(member)} />
                        </div>
                      ) : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

        </Card>
      ) : null}

      {canManageTeachers ? (
        <Card className="p-4">
          <h2>Hồ sơ giáo viên</h2>
          <p className="mt-1 text-sm text-muted">Hồ sơ dùng để phân công lớp; không cần có tài khoản đăng nhập.</p>
          {teachers.length === 0 ? <p className="mt-4 text-muted">Chưa có hồ sơ giáo viên nào.</p> : (
            <ul className="mt-4 divide-y">
              {teachers.map((teacher) => (
                <li key={teacher.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                  <div><span className="font-semibold">{teacher.fullName}</span> <span className="text-sm text-muted">· {TEACHER_STATUS_LABELS[teacher.status]}{teacher.phone ? ` · ${teacher.phone}` : ""}</span></div>
                  <IconButton icon={teacher.status === "ACTIVE" ? "archive" : "refresh"} label={teacher.status === "ACTIVE" ? "Lưu trữ" : "Khôi phục"} disabled={isBusy} onClick={() => void run(() => changeTeacherProfileStatus(tenantId, teacher.id, teacher.status === "ACTIVE" ? "archive" : "restore"), teacher.status === "ACTIVE" ? "Đã lưu trữ hồ sơ." : "Đã khôi phục hồ sơ.")} />
                </li>
              ))}
            </ul>
          )}
        </Card>
      ) : null}
      </div>
      {adding === "member" ? (
        <Dialog title="Thêm nhân sự" onClose={closeLayer}>
          <form className="space-y-4" onSubmit={submitMember}>
            <div className="grid gap-4">
              <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-identifier">Email hoặc số điện thoại</label><Input id="staff-identifier" required value={identifier} onChange={(event) => setIdentifier(event.target.value)} /></div>
              <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-display-name">Tên hiển thị (nếu tạo tài khoản mới)</label><Input id="staff-display-name" maxLength={100} value={displayName} onChange={(event) => setDisplayName(event.target.value)} /></div>
            </div>
            <div><span className="mb-1 block text-sm font-semibold">Vai trò</span><RoleCheckboxes idPrefix="add" value={roles} customRoles={customRoles} onChange={setRoles} disabled={isBusy} /></div>
            {usesTeacherProfile(roles) ? (
              <div className="grid gap-4">
                <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-teacher">Gắn hồ sơ giáo viên có sẵn</label>
                  <select id="staff-teacher" className={selectClass} value={teacherId} onChange={(event) => setTeacherId(event.target.value)}><option value="">Không / tạo mới bên dưới</option>{activeTeachers.map((teacher) => <option key={teacher.id} value={teacher.id}>{teacher.fullName}</option>)}</select></div>
                {!teacherId ? <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-teacher-name">Hoặc tạo hồ sơ mới: họ tên giáo viên</label><Input id="staff-teacher-name" value={teacherName} onChange={(event) => setTeacherName(event.target.value)} /></div> : null}
              </div>
            ) : null}
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-password">Mật khẩu khởi tạo</label><Input id="staff-password" type="password" autoComplete="new-password" minLength={8} maxLength={72} value={initialPassword} onChange={(event) => setInitialPassword(event.target.value)} />
              <p className="mt-1 text-xs text-muted">Chỉ cần khi email/SĐT chưa có tài khoản. Hãy trao riêng và yêu cầu người đó đổi ngay sau khi đăng nhập.</p></div>
            {actionError ? <Alert tone="danger">{actionError}</Alert> : null}
            <Button type="submit" icon="done" disabled={isBusy || roles.length === 0}>{isBusy ? "Đang lưu…" : "Thêm nhân sự"}</Button>
          </form>
        </Dialog>
      ) : null}
      {adding === "teacher" ? (
        <Dialog title="Tạo hồ sơ giáo viên" onClose={closeLayer}>
          <form className="grid gap-4" onSubmit={submitTeacher}>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="teacher-name">Họ tên</label><Input id="teacher-name" required value={teacherName} onChange={(event) => setTeacherName(event.target.value)} /></div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="teacher-phone">Điện thoại</label><Input id="teacher-phone" value={teacherPhone} onChange={(event) => setTeacherPhone(event.target.value)} /></div>
            {actionError ? <Alert tone="danger">{actionError}</Alert> : null}
            <div><Button type="submit" icon="done" disabled={isBusy}>Tạo hồ sơ</Button></div>
          </form>
        </Dialog>
      ) : null}
      {editing ? (
        <Dialog title={`Vai trò của ${editing.displayName}`} onClose={closeLayer}>
          <div className="grid gap-4">
            <RoleCheckboxes idPrefix={`edit-${editing.userId}`} value={editRoles} customRoles={customRoles} onChange={setEditRoles} disabled={isBusy} />
            {actionError ? <Alert tone="danger">{actionError}</Alert> : null}
            <div><Button icon="save" disabled={isBusy || editRoles.length === 0} onClick={() => void run(() => { const chosen = splitRoles(editRoles); return updateStaffMemberRoles(tenantId, editing.userId, chosen.roles, chosen.customRoleIds); }, "Đã đổi vai trò.").then((ok) => ok && setEditing(undefined))}>Lưu vai trò</Button></div>
          </div>
        </Dialog>
      ) : null}
      {revoking ? (
        <ConfirmDialog title={`Thu hồi quyền của ${revoking.displayName}`} confirmLabel="Thu hồi quyền" tone="danger" onCancel={() => setRevoking(undefined)} onConfirm={async () => { await run(() => revokeStaffMember(tenantId, revoking.userId), "Đã thu hồi quyền truy cập."); setRevoking(undefined); }}>
          Người này sẽ không còn vào được trung tâm. Dữ liệu họ đã ghi vẫn giữ nguyên.
        </ConfirmDialog>
      ) : null}
    </div>
  );
}
