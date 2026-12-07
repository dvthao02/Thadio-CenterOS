"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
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
import type { StaffMember, StaffRole, Teacher } from "@/types/staff";

import { getStaffActionMessage, STAFF_ROLES, STAFF_ROLE_LABELS, STAFF_STATUS_LABELS, TEACHER_STATUS_LABELS } from "./staff-presenter";

/** Người giám hộ (role GUARDIAN) cũng là thành viên của tổ chức nhưng được quản lý ở trang học viên, không phải nhân sự. */
function staffOnly(members: StaffMember[]): StaffMember[] {
  return members.filter((member) => member.roles.some((role) => (role as string) !== "GUARDIAN"));
}

const selectClass = "min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3";

function RoleCheckboxes({ idPrefix, value, onChange, disabled }: { idPrefix: string; value: StaffRole[]; onChange: (roles: StaffRole[]) => void; disabled?: boolean }) {
  return (
    <fieldset className="flex flex-wrap gap-3" disabled={disabled}>
      <legend className="sr-only">Vai trò</legend>
      {STAFF_ROLES.map((role) => (
        <label key={role} htmlFor={`${idPrefix}-${role}`} className="inline-flex min-h-11 items-center gap-2 text-sm">
          <input id={`${idPrefix}-${role}`} type="checkbox" className="h-5 w-5" checked={value.includes(role)} onChange={(event) => onChange(event.target.checked ? [...value, role] : value.filter((item) => item !== role))} />
          {STAFF_ROLE_LABELS[role]}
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
  const [editing, setEditing] = useState<string>();
  const [editRoles, setEditRoles] = useState<StaffRole[]>([]);
  // Form thêm nhân sự. Mật khẩu chỉ nằm trong state của form và bị xóa ngay sau khi gửi.
  const [identifier, setIdentifier] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [initialPassword, setInitialPassword] = useState("");
  const [roles, setRoles] = useState<StaffRole[]>(["TEACHER"]);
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

  async function run(action: () => Promise<unknown>, success: string): Promise<boolean> {
    setIsBusy(true); setActionError(undefined); setMessage("");
    try { await action(); await reload(tenantId); setMessage(success); return true; }
    catch (error) { setActionError(getStaffActionMessage(error)); return false; }
    finally { setIsBusy(false); }
  }

  async function submitMember(event: FormEvent) {
    event.preventDefault();
    const ok = await run(async () => {
      let linkId = teacherId || undefined;
      if (roles.includes("TEACHER") && !linkId && teacherName.trim()) {
        linkId = (await createTeacherProfile(tenantId, { fullName: teacherName.trim(), phone: teacherPhone.trim() || undefined })).id;
      }
      await addStaffMember(tenantId, {
        identifier: identifier.trim(), roles, teacherId: roles.includes("TEACHER") ? linkId : undefined,
        displayName: displayName.trim() || undefined, initialPassword: initialPassword || undefined,
      });
    }, "Đã thêm nhân sự. Hãy trao mật khẩu khởi tạo (nếu có) riêng cho họ và nhắc đổi ngay sau khi đăng nhập.");
    setInitialPassword("");
    if (ok) { setIdentifier(""); setDisplayName(""); setTeacherId(""); setTeacherName(""); setTeacherPhone(""); }
  }

  async function submitTeacher(event: FormEvent) {
    event.preventDefault();
    const ok = await run(() => createTeacherProfile(tenantId, { fullName: teacherName.trim(), phone: teacherPhone.trim() || undefined }), "Đã tạo hồ sơ giáo viên.");
    if (ok) { setTeacherName(""); setTeacherPhone(""); }
  }

  if (isLoading) return <Spinner label="Đang tải nhân sự" />;
  if (loadError) return <ErrorNotice error={loadError} />;
  if (!canManageMembers && !canManageTeachers) return <Alert>Chỉ chủ tổ chức mới quản lý nhân sự.</Alert>;
  const activeTeachers = teachers.filter((teacher) => teacher.status === "ACTIVE");

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div>
        <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Quản lý</p>
        <h1 className="mt-1 text-3xl font-black">Nhân sự</h1>
        <p className="mt-2 text-slate-600">Thêm giáo viên, kế toán, quản lý và cấp quyền đăng nhập. Phụ huynh được cấp tài khoản ở trang chi tiết học viên.</p>
      </div>
      {actionError ? <Alert tone="danger">{actionError}</Alert> : null}
      {message ? <Alert tone="success">{message}</Alert> : null}

      {canManageMembers ? (
        <Card className="p-5">
          <h2 className="text-xl font-bold">Thành viên</h2>
          <div className="mt-4 overflow-x-auto">
            <table className="w-full min-w-[640px] text-left text-sm">
              <caption className="sr-only">Danh sách nhân sự của tổ chức</caption>
              <thead><tr className="border-b text-slate-600"><th className="py-2 pr-3">Tên</th><th className="pr-3">Email / SĐT</th><th className="pr-3">Vai trò</th><th className="pr-3">Hồ sơ giáo viên</th><th>Thao tác</th></tr></thead>
              <tbody>
                {staffOnly(members).map((member) => (
                  <tr key={member.userId} className="border-b align-top">
                    <td className="py-3 pr-3 font-semibold">{member.displayName}<div className="text-xs font-normal text-slate-500">{STAFF_STATUS_LABELS[member.status]}</div></td>
                    <td className="pr-3">{member.email ?? member.phone ?? "—"}</td>
                    <td className="pr-3">
                      {editing === member.userId ? (
                        <div>
                          <RoleCheckboxes idPrefix={`edit-${member.userId}`} value={editRoles} onChange={setEditRoles} disabled={isBusy} />
                          <div className="mt-2 flex gap-2">
                            <Button disabled={isBusy || editRoles.length === 0} onClick={() => void run(() => updateStaffMemberRoles(tenantId, member.userId, editRoles), "Đã đổi vai trò.").then((ok) => ok && setEditing(undefined))}>Lưu vai trò</Button>
                            <Button variant="secondary" onClick={() => setEditing(undefined)}>Hủy</Button>
                          </div>
                        </div>
                      ) : member.roles.map((role) => STAFF_ROLE_LABELS[role]).join(", ")}
                    </td>
                    <td className="pr-3">
                      {member.status === "ACTIVE" && member.roles.includes("TEACHER") ? (
                        <select aria-label={`Hồ sơ giáo viên của ${member.displayName}`} className={selectClass} value={member.teacherId ?? ""} disabled={isBusy}
                          onChange={(event) => void run(() => updateStaffMemberTeacher(tenantId, member.userId, event.target.value || null), "Đã cập nhật liên kết hồ sơ giáo viên.")}>
                          <option value="">Chưa gắn</option>
                          {activeTeachers.map((teacher) => <option key={teacher.id} value={teacher.id}>{teacher.fullName}</option>)}
                        </select>
                      ) : member.teacherName ?? "—"}
                    </td>
                    <td>
                      {member.status === "ACTIVE" && editing !== member.userId ? (
                        <div className="flex flex-wrap gap-2">
                          <Button variant="secondary" disabled={isBusy} onClick={() => { setEditing(member.userId); setEditRoles(member.roles); }}>Đổi vai trò</Button>
                          <Button variant="danger" disabled={isBusy} onClick={() => { if (window.confirm(`Thu hồi quyền truy cập của ${member.displayName}?`)) void run(() => revokeStaffMember(tenantId, member.userId), "Đã thu hồi quyền truy cập."); }}>Thu hồi</Button>
                        </div>
                      ) : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <form className="mt-6 space-y-4 border-t pt-5" onSubmit={submitMember}>
            <h3 className="text-lg font-bold">Thêm nhân sự</h3>
            <div className="grid gap-4 sm:grid-cols-2">
              <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-identifier">Email hoặc số điện thoại</label><Input id="staff-identifier" required value={identifier} onChange={(event) => setIdentifier(event.target.value)} /></div>
              <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-display-name">Tên hiển thị (nếu tạo tài khoản mới)</label><Input id="staff-display-name" maxLength={100} value={displayName} onChange={(event) => setDisplayName(event.target.value)} /></div>
            </div>
            <div><span className="mb-1 block text-sm font-semibold">Vai trò</span><RoleCheckboxes idPrefix="add" value={roles} onChange={setRoles} disabled={isBusy} /></div>
            {roles.includes("TEACHER") ? (
              <div className="grid gap-4 sm:grid-cols-2">
                <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-teacher">Gắn hồ sơ giáo viên có sẵn</label>
                  <select id="staff-teacher" className={selectClass} value={teacherId} onChange={(event) => setTeacherId(event.target.value)}><option value="">Không / tạo mới bên dưới</option>{activeTeachers.map((teacher) => <option key={teacher.id} value={teacher.id}>{teacher.fullName}</option>)}</select></div>
                {!teacherId ? <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-teacher-name">Hoặc tạo hồ sơ mới: họ tên giáo viên</label><Input id="staff-teacher-name" value={teacherName} onChange={(event) => setTeacherName(event.target.value)} /></div> : null}
              </div>
            ) : null}
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="staff-password">Mật khẩu khởi tạo</label><Input id="staff-password" type="password" autoComplete="new-password" minLength={8} maxLength={72} value={initialPassword} onChange={(event) => setInitialPassword(event.target.value)} />
              <p className="mt-1 text-xs text-slate-500">Chỉ cần khi email/SĐT chưa có tài khoản. Hãy trao riêng và yêu cầu người đó đổi ngay sau khi đăng nhập.</p></div>
            <Button type="submit" disabled={isBusy || roles.length === 0}>{isBusy ? "Đang lưu…" : "Thêm nhân sự"}</Button>
          </form>
        </Card>
      ) : null}

      {canManageTeachers ? (
        <Card className="p-5">
          <h2 className="text-xl font-bold">Hồ sơ giáo viên</h2>
          <p className="mt-1 text-sm text-slate-600">Hồ sơ dùng để phân công lớp; không cần có tài khoản đăng nhập.</p>
          {teachers.length === 0 ? <p className="mt-4 text-slate-600">Chưa có hồ sơ giáo viên nào.</p> : (
            <ul className="mt-4 divide-y">
              {teachers.map((teacher) => (
                <li key={teacher.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                  <div><span className="font-semibold">{teacher.fullName}</span> <span className="text-sm text-slate-500">· {TEACHER_STATUS_LABELS[teacher.status]}{teacher.phone ? ` · ${teacher.phone}` : ""}</span></div>
                  <Button variant="secondary" disabled={isBusy} onClick={() => void run(() => changeTeacherProfileStatus(tenantId, teacher.id, teacher.status === "ACTIVE" ? "archive" : "restore"), teacher.status === "ACTIVE" ? "Đã lưu trữ hồ sơ." : "Đã khôi phục hồ sơ.")}>{teacher.status === "ACTIVE" ? "Lưu trữ" : "Khôi phục"}</Button>
                </li>
              ))}
            </ul>
          )}
          <form className="mt-5 grid gap-4 border-t pt-5 sm:grid-cols-[1fr_1fr_auto] sm:items-end" onSubmit={submitTeacher}>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="teacher-name">Họ tên</label><Input id="teacher-name" required value={teacherName} onChange={(event) => setTeacherName(event.target.value)} /></div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="teacher-phone">Điện thoại</label><Input id="teacher-phone" value={teacherPhone} onChange={(event) => setTeacherPhone(event.target.value)} /></div>
            <Button type="submit" disabled={isBusy}>Tạo hồ sơ</Button>
          </form>
        </Card>
      ) : null}
    </div>
  );
}
