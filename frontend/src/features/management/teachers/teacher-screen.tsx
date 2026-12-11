"use client";

import { type FormEvent, useCallback, useEffect, useRef, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, IconButton } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Pager } from "@/components/ui/pager";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { changeTeacherProfileStatus, createTeacherProfile, listTeacherProfiles, updateTeacherProfile } from "@/services/staff-service";
import type { Teacher, TeacherStatus } from "@/types/staff";

const PAGE_SIZE = 20;

interface TeacherFormValue {
  fullName: string;
  phone: string;
  email: string;
}

const EMPTY_FORM: TeacherFormValue = { fullName: "", phone: "", email: "" };

export function TeacherScreen() {
  const { membership, isLoading: isMembershipLoading } = useSelectedMembership();
  const toast = useToast();
  const [teachers, setTeachers] = useState<Teacher[]>([]);
  const [status, setStatus] = useState<TeacherStatus | "">("ACTIVE");
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState<unknown>();
  const [formError, setFormError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [editing, setEditing] = useState<Teacher | "new">();
  const [form, setForm] = useState<TeacherFormValue>(EMPTY_FORM);
  const [changingStatus, setChangingStatus] = useState<Teacher>();
  const reloadRequest = useRef(0);

  const canRead = membership?.permissions.includes("teacher.read") ?? false;
  const canManage = membership?.permissions.includes("teacher.manage") ?? false;

  const reload = useCallback(async () => {
    const request = ++reloadRequest.current;
    if (!membership || !canRead) {
      setIsLoading(false);
      return;
    }
    setIsLoading(true);
    setLoadError(undefined);
    try {
      const result = await listTeacherProfiles(membership.tenantId, { status, page, size: PAGE_SIZE });
      if (request !== reloadRequest.current) return;
      setTeachers(result.items);
      setTotal(result.totalItems);
    } catch (error) {
      if (request === reloadRequest.current) setLoadError(error);
    } finally {
      if (request === reloadRequest.current) setIsLoading(false);
    }
  }, [canRead, membership, page, status]);

  useEffect(() => {
    const timer = setTimeout(() => { void reload(); }, 0);
    return () => clearTimeout(timer);
  }, [reload]);

  function openCreate() {
    setForm(EMPTY_FORM);
    setFormError(undefined);
    setEditing("new");
  }

  function openEdit(teacher: Teacher) {
    setForm({ fullName: teacher.fullName, phone: teacher.phone ?? "", email: teacher.email ?? "" });
    setFormError(undefined);
    setEditing(teacher);
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!membership || !editing) return;
    setIsSubmitting(true);
    setFormError(undefined);
    try {
      const input = { fullName: form.fullName.trim(), phone: form.phone.trim() || undefined, email: form.email.trim() || undefined };
      if (editing === "new") {
        await createTeacherProfile(membership.tenantId, input);
        toast("Đã tạo hồ sơ giáo viên.");
      } else {
        await updateTeacherProfile(membership.tenantId, editing.id, { ...input, version: editing.version });
        toast("Đã cập nhật hồ sơ giáo viên.");
      }
      setEditing(undefined);
      await reload();
    } catch (error) {
      setFormError(error);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (isMembershipLoading) return <Spinner label="Đang tải giáo viên" />;
  if (!membership || !canRead) return <Alert tone="warning">Bạn không có quyền xem danh sách giáo viên.</Alert>;

  return (
    <div>
      <PageHeader title="Giáo viên" meta={`${total} hồ sơ`} actions={canManage ? <Button size="sm" icon="plus" onClick={openCreate}>Thêm giáo viên</Button> : undefined} />
      <div className="mb-3 flex flex-wrap items-center gap-2">
        <label className="font-semibold" htmlFor="teacher-status">Trạng thái</label>
        <select id="teacher-status" value={status} onChange={(event) => { setStatus(event.target.value as TeacherStatus | ""); setPage(0); }}>
          <option value="ACTIVE">Đang hoạt động</option>
          <option value="ARCHIVED">Đã lưu trữ</option>
          <option value="">Tất cả</option>
        </select>
      </div>
      {loadError ? <div className="mb-3"><ErrorNotice error={loadError} /></div> : null}
      {isLoading ? <Spinner label="Đang tải danh sách giáo viên" /> : (
        <div className="ui-table-wrap">
          <table className="ui-table ui-table--stack min-[681px]:min-w-[680px]">
            <caption className="sr-only">Danh sách hồ sơ giáo viên</caption>
            <thead><tr><th>Họ tên</th><th>Điện thoại</th><th>Email</th><th>Trạng thái</th><th><span className="sr-only">Thao tác</span></th></tr></thead>
            <tbody>
              {teachers.length === 0 ? <tr><td colSpan={5} className="text-center text-muted">Chưa có hồ sơ giáo viên phù hợp.</td></tr> : teachers.map((teacher) => (
                <tr key={teacher.id}>
                  <td className="font-semibold" data-label="Họ tên">{teacher.fullName}</td>
                  <td data-label="Điện thoại">{teacher.phone ?? "—"}</td>
                  <td data-label="Email">{teacher.email ?? "—"}</td>
                  <td data-label="Trạng thái"><Badge tone={teacher.status === "ACTIVE" ? "success" : "neutral"}>{teacher.status === "ACTIVE" ? "Đang hoạt động" : "Đã lưu trữ"}</Badge></td>
                  <td>
                    {canManage ? <div className="flex justify-end gap-1">{teacher.status === "ACTIVE" ? <IconButton icon="edit" label={`Sửa ${teacher.fullName}`} onClick={() => openEdit(teacher)} /> : null}<IconButton icon={teacher.status === "ACTIVE" ? "archive" : "refresh"} label={teacher.status === "ACTIVE" ? `Lưu trữ ${teacher.fullName}` : `Khôi phục ${teacher.fullName}`} variant={teacher.status === "ACTIVE" ? "danger" : "ghost"} onClick={() => setChangingStatus(teacher)} /></div> : null}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {!isLoading && total > 0 ? <Pager page={page} size={PAGE_SIZE} total={total} unit="giáo viên" onPage={setPage} /> : null}

      {editing ? (
        <Dialog title={editing === "new" ? "Thêm giáo viên" : `Sửa ${editing.fullName}`} onClose={() => { if (!isSubmitting) setEditing(undefined); }}>
          <form className="space-y-4" onSubmit={submit}>
            <div><label className="mb-1 block font-semibold" htmlFor="teacher-name">Họ tên</label><Input id="teacher-name" required maxLength={150} disabled={isSubmitting} value={form.fullName} onChange={(event) => setForm({ ...form, fullName: event.target.value })} /></div>
            <div><label className="mb-1 block font-semibold" htmlFor="teacher-phone">Điện thoại</label><Input id="teacher-phone" type="tel" maxLength={30} disabled={isSubmitting} value={form.phone} onChange={(event) => setForm({ ...form, phone: event.target.value })} /></div>
            <div><label className="mb-1 block font-semibold" htmlFor="teacher-email">Email</label><Input id="teacher-email" type="email" maxLength={254} disabled={isSubmitting} value={form.email} onChange={(event) => setForm({ ...form, email: event.target.value })} /></div>
            {formError ? <ErrorNotice error={formError} /> : null}
            <div className="flex gap-2"><Button type="submit" icon="save" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu hồ sơ"}</Button><Button variant="secondary" disabled={isSubmitting} onClick={() => setEditing(undefined)}>Hủy</Button></div>
          </form>
        </Dialog>
      ) : null}

      {changingStatus ? (
        <ConfirmDialog
          title={changingStatus.status === "ACTIVE" ? `Lưu trữ ${changingStatus.fullName}` : `Khôi phục ${changingStatus.fullName}`}
          confirmLabel={changingStatus.status === "ACTIVE" ? "Lưu trữ" : "Khôi phục"}
          tone={changingStatus.status === "ACTIVE" ? "danger" : "primary"}
          onCancel={() => setChangingStatus(undefined)}
          onConfirm={async () => {
            const action = changingStatus.status === "ACTIVE" ? "archive" : "restore";
            await changeTeacherProfileStatus(membership.tenantId, changingStatus.id, action);
            setChangingStatus(undefined);
            toast(action === "archive" ? "Đã lưu trữ hồ sơ giáo viên." : "Đã khôi phục hồ sơ giáo viên.");
            await reload();
          }}
        >
          {changingStatus.status === "ACTIVE" ? "Hồ sơ sẽ không còn xuất hiện khi phân công mới. Các lớp và lịch sử cũ vẫn được giữ." : "Hồ sơ sẽ có thể được chọn để phân công lớp."}
        </ConfirmDialog>
      ) : null}
    </div>
  );
}
