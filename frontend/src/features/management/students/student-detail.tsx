"use client";

import { type FormEvent, useCallback, useEffect, useRef, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { ActionLayer } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { PasswordResetDialog } from "@/components/password-reset-dialog";
import { useToast } from "@/components/ui/toast";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatDate } from "@/lib/utils";
import {
  changeStudentArchiveStatus,
  createGuardian,
  getGuardian,
  getGuardianAccount,
  getStudent,
  grantGuardianAccount,
  linkGuardian,
  listGuardians,
  listStudentGuardians,
  revokeGuardianAccount, issueGuardianPasswordLink,
  revokeGuardianLink,
  updateGuardian,
  updateStudent,
} from "@/services/student-service";
import type { Guardian, GuardianAccount, GuardianRelationship, Student, StudentGuardian } from "@/types/student";

import { StudentCheckInCard } from "./student-check-in-card";
import { isPlanLimitError, PlanLimitNotice } from "../subscription/plan-limit-notice";

const RELATIONSHIP_LABELS: Record<GuardianRelationship, string> = {
  FATHER: "Bố/Cha", MOTHER: "Mẹ/Má", GRANDPARENT: "Ông/Bà", SIBLING: "Anh/Chị/Em", RELATIVE: "Họ hàng", OTHER: "Khác",
};

function guardianIdOf(guardian: StudentGuardian): string {
  return guardian.guardianId ?? guardian.id;
}

function GuardianAccountPanel({ tenantId, guardianId, canManage }: { tenantId: string; guardianId: string; canManage: boolean }) {
  const [account, setAccount] = useState<GuardianAccount>();
  const [identifier, setIdentifier] = useState(""); const [displayName, setDisplayName] = useState(""); const [initialPassword, setInitialPassword] = useState("");
  const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false);
  const [isRevoking, setIsRevoking] = useState(false); const [isResetting, setIsResetting] = useState(false);

  const load = useCallback(async () => { setIsLoading(true); setError(undefined); try { setAccount(await getGuardianAccount(tenantId, guardianId)); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [guardianId, tenantId]);
  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);

  async function grant(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setIsSubmitting(true); setError(undefined);
    try { setAccount(await grantGuardianAccount(tenantId, guardianId, { identifier: identifier.trim(), displayName: displayName.trim() || undefined, initialPassword: initialPassword || undefined })); setIdentifier(""); setDisplayName(""); setInitialPassword(""); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }

  return (
    <div className="mt-3 border-t border-line pt-3">
      {isLoading ? <Spinner label="Đang kiểm tra tài khoản" /> : null}
      {error ? <ErrorNotice error={error} /> : null}
      {!isLoading && account ? (
        <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
          <span className={account.linked ? undefined : "text-muted"}>{account.linked ? `Đã cấp tài khoản cho ${account.displayName || account.email || account.phone || "người giám hộ"}.` : "Chưa cấp tài khoản phụ huynh."}</span>
          {canManage && account.linked ? (
            <span className="flex gap-1">
              <IconButton icon="key" label="Cấp lại mật khẩu" onClick={() => setIsResetting(true)} />
              <IconButton icon="lock" label="Thu hồi tài khoản" variant="danger" onClick={() => setIsRevoking(true)} />
            </span>
          ) : null}
          {isResetting ? <PasswordResetDialog name={account.displayName || account.email || account.phone || "người giám hộ"} recipient="learning" issue={(confirmation) => issueGuardianPasswordLink(tenantId, guardianId, confirmation)} onClose={() => setIsResetting(false)} /> : null}
          {canManage && !account.linked ? (
            <ActionLayer label="Cấp tài khoản" icon="key" title="Tài khoản phụ huynh">{() => (
              <form className="space-y-3" onSubmit={grant}>
                <div><label className="mb-1 block text-sm font-semibold" htmlFor={`identifier-${guardianId}`}>Email hoặc số điện thoại</label><Input id={`identifier-${guardianId}`} required value={identifier} onChange={(event) => setIdentifier(event.target.value)} disabled={isSubmitting} /></div>
                <div><label className="mb-1 block text-sm font-semibold" htmlFor={`display-name-${guardianId}`}>Tên hiển thị (không bắt buộc)</label><Input id={`display-name-${guardianId}`} value={displayName} onChange={(event) => setDisplayName(event.target.value)} disabled={isSubmitting} /></div>
                <div><label className="mb-1 block text-sm font-semibold" htmlFor={`password-${guardianId}`}>Mật khẩu khởi tạo</label><Input id={`password-${guardianId}`} type="password" autoComplete="new-password" minLength={8} value={initialPassword} onChange={(event) => setInitialPassword(event.target.value)} disabled={isSubmitting} /><p className="mt-1 text-xs text-muted">Bắt buộc khi định danh chưa có tài khoản. Hãy trao riêng và yêu cầu phụ huynh đổi ngay.</p></div>
                {error ? <ErrorNotice error={error} /> : null}
                <Button type="submit" icon="done" disabled={isSubmitting}>{isSubmitting ? "Đang cấp…" : "Cấp tài khoản"}</Button>
              </form>
            )}</ActionLayer>
          ) : null}
        </div>
      ) : null}
      {isRevoking ? (
        <ConfirmDialog title="Thu hồi tài khoản phụ huynh" confirmLabel="Thu hồi" tone="danger" onCancel={() => setIsRevoking(false)} onConfirm={async () => { setAccount(await revokeGuardianAccount(tenantId, guardianId)); setIsRevoking(false); }}>
          Thu hồi quyền truy cập Learning Portal của người giám hộ này?
        </ConfirmDialog>
      ) : null}
    </div>
  );
}

function GuardianEditForm({ tenantId, guardianId, onSaved, onCancel }: { tenantId: string; guardianId: string; onSaved: () => Promise<void>; onCancel: () => void }) {
  const [current, setCurrent] = useState<Guardian>(); const [fullName, setFullName] = useState(""); const [phone, setPhone] = useState(""); const [email, setEmail] = useState("");
  const [error, setError] = useState<unknown>(); const [isSubmitting, setIsSubmitting] = useState(false);
  useEffect(() => { getGuardian(tenantId, guardianId).then((value) => { setCurrent(value); setFullName(value.fullName); setPhone(value.phone ?? ""); setEmail(value.email ?? ""); }).catch(setError); }, [guardianId, tenantId]);
  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (!current) return; setIsSubmitting(true); setError(undefined);
    try { await updateGuardian(tenantId, guardianId, { fullName: fullName.trim(), phone: phone.trim() || undefined, email: email.trim() || undefined, version: current.version }); await onSaved(); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }
  return (
    <form className="grid gap-3" onSubmit={save}>
      <Input aria-label="Họ tên người giám hộ" required maxLength={150} value={fullName} onChange={(event) => setFullName(event.target.value)} disabled={!current || isSubmitting} />
      <Input aria-label="Số điện thoại người giám hộ" type="tel" minLength={8} maxLength={20} placeholder="Số điện thoại" value={phone} onChange={(event) => setPhone(event.target.value)} disabled={!current || isSubmitting} />
      <Input aria-label="Email người giám hộ" type="email" placeholder="Email" value={email} onChange={(event) => setEmail(event.target.value)} disabled={!current || isSubmitting} />
      {error ? <ErrorNotice error={error} /> : null}
      <div className="flex gap-2"><Button type="submit" icon="save" disabled={!current || isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu người giám hộ"}</Button><Button variant="ghost" onClick={onCancel}>Bỏ qua</Button></div>
    </form>
  );
}

function GuardianCard({ tenantId, studentId, guardian, canManage, onChanged }: { tenantId: string; studentId: string; guardian: StudentGuardian; canManage: boolean; onChanged: () => Promise<void> }) {
  const [error, setError] = useState<unknown>(); const [isSubmitting, setIsSubmitting] = useState(false); const [isEditing, setIsEditing] = useState(false); const [isRevoking, setIsRevoking] = useState(false);
  const guardianId = guardianIdOf(guardian);
  async function setPrimary() {
    setIsSubmitting(true); setError(undefined);
    try { await linkGuardian(tenantId, studentId, guardianId, guardian.relationship, true); await onChanged(); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }
  return (
    <Card className="p-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div><p className="font-semibold">{guardian.fullName}</p><p className="mt-1 text-sm text-muted">{RELATIONSHIP_LABELS[guardian.relationship]} · {guardian.phone || guardian.email || "Chưa có liên hệ"}</p></div>
        <div className="flex items-center gap-1">
          {guardian.isPrimary ? <Badge tone="info">Người chính</Badge> : null}
          {canManage ? (
            <>
              {!guardian.isPrimary ? <IconButton icon="done" label="Đặt làm người chính" onClick={() => void setPrimary()} disabled={isSubmitting} /> : null}
              <IconButton icon="edit" label="Sửa thông tin" onClick={() => setIsEditing(true)} />
              <IconButton icon="userMinus" label="Gỡ liên kết" variant="danger" onClick={() => setIsRevoking(true)} />
            </>
          ) : null}
        </div>
      </div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {isEditing ? (
        <Dialog title={`Sửa người giám hộ: ${guardian.fullName}`} onClose={() => setIsEditing(false)}>
          <GuardianEditForm tenantId={tenantId} guardianId={guardianId} onSaved={async () => { setIsEditing(false); await onChanged(); }} onCancel={() => setIsEditing(false)} />
        </Dialog>
      ) : null}
      {isRevoking ? (
        <ConfirmDialog title="Gỡ liên kết người giám hộ" confirmLabel="Gỡ liên kết" tone="danger" onCancel={() => setIsRevoking(false)} onConfirm={async () => { await revokeGuardianLink(tenantId, studentId, guardianId); setIsRevoking(false); await onChanged(); }}>
          Gỡ liên kết với {guardian.fullName}?
        </ConfirmDialog>
      ) : null}
      <GuardianAccountPanel tenantId={tenantId} guardianId={guardianId} canManage={canManage} />
    </Card>
  );
}

function GuardianLinker({ tenantId, studentId, linkedIds, onChanged }: { tenantId: string; studentId: string; linkedIds: Set<string>; onChanged: () => Promise<void> }) {
  const [query, setQuery] = useState(""); const [results, setResults] = useState<Guardian[]>([]); const [relationship, setRelationship] = useState<GuardianRelationship>("OTHER"); const [isPrimary, setIsPrimary] = useState(false);
  const [error, setError] = useState<unknown>(); const [isSearching, setIsSearching] = useState(false); const [linkingId, setLinkingId] = useState<string>();
  async function search(event: FormEvent<HTMLFormElement>) { event.preventDefault(); setIsSearching(true); setError(undefined); try { setResults((await listGuardians(tenantId, query.trim())).items); } catch (reason) { setError(reason); } finally { setIsSearching(false); } }
  async function link(guardian: Guardian) { setLinkingId(guardian.id); setError(undefined); try { await linkGuardian(tenantId, studentId, guardian.id, relationship, isPrimary); await onChanged(); setResults((current) => current.filter((item) => item.id !== guardian.id)); } catch (reason) { setError(reason); } finally { setLinkingId(undefined); } }
  return (
    <div><p className="text-sm text-muted">Tìm hồ sơ người giám hộ đang hoạt động rồi chọn mối quan hệ.</p>
      <form className="mt-4 flex flex-col gap-2 sm:flex-row" onSubmit={search}><div className="flex-1"><label className="sr-only" htmlFor="guardian-query">Tên, email hoặc số điện thoại</label><Input id="guardian-query" required placeholder="Tên, email hoặc số điện thoại" value={query} onChange={(event) => setQuery(event.target.value)} /></div><Button type="submit" icon="search" disabled={isSearching}>{isSearching ? "Đang tìm…" : "Tìm người giám hộ"}</Button></form>
      <div className="mt-3 grid gap-3 sm:grid-cols-2"><div><label className="mb-1 block text-sm font-semibold" htmlFor="relationship">Quan hệ</label><select id="relationship" className="w-full" value={relationship} onChange={(event) => setRelationship(event.target.value as GuardianRelationship)}>{Object.entries(RELATIONSHIP_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></div><label className="flex min-h-11 items-center gap-2 self-end rounded-control border border-line px-3 text-sm font-semibold"><input type="checkbox" checked={isPrimary} onChange={(event) => setIsPrimary(event.target.checked)} /> Đặt làm người chính</label></div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {results.length ? <div className="mt-4 divide-y divide-line rounded-control border border-line">{results.map((guardian) => <div key={guardian.id} className="flex items-center justify-between gap-3 p-3"><div><p className="font-semibold">{guardian.fullName}</p><p className="text-xs text-muted">{guardian.phone || guardian.email || "Chưa có liên hệ"}</p></div><Button variant="secondary" disabled={linkedIds.has(guardian.id) || linkingId === guardian.id} onClick={() => void link(guardian)}>{linkedIds.has(guardian.id) ? "Đã liên kết" : linkingId === guardian.id ? "Đang liên kết…" : "Liên kết"}</Button></div>)}</div> : null}
    </div>
  );
}

function GuardianCreator({ tenantId, studentId, onChanged, onDone }: { tenantId: string; studentId: string; onChanged: () => Promise<void>; onDone: () => void }) {
  const [fullName, setFullName] = useState(""); const [phone, setPhone] = useState(""); const [email, setEmail] = useState(""); const [relationship, setRelationship] = useState<GuardianRelationship>("MOTHER"); const [isPrimary, setIsPrimary] = useState(false);
  const [error, setError] = useState<unknown>(); const [isSubmitting, setIsSubmitting] = useState(false);
  // Nhớ hồ sơ đã tạo: nếu bước liên kết lỗi, bấm lại chỉ liên kết, không tạo trùng.
  const createdId = useRef("");
  const changed = () => { createdId.current = ""; };
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setIsSubmitting(true); setError(undefined);
    try {
      if (!createdId.current) createdId.current = (await createGuardian(tenantId, { fullName: fullName.trim(), phone: phone.trim() || undefined, email: email.trim() || undefined })).id;
      await linkGuardian(tenantId, studentId, createdId.current, relationship, isPrimary);
      createdId.current = ""; setFullName(""); setPhone(""); setEmail(""); setIsPrimary(false);
      await onChanged();
      onDone();
    } catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }
  return (
    <div>
      <form className="grid gap-3" onSubmit={submit}>
        <Input aria-label="Họ tên phụ huynh mới" required maxLength={150} placeholder="Họ và tên" value={fullName} onChange={(event) => { setFullName(event.target.value); changed(); }} />
        <Input aria-label="Số điện thoại phụ huynh mới" type="tel" minLength={8} maxLength={20} placeholder="Số điện thoại" value={phone} onChange={(event) => { setPhone(event.target.value); changed(); }} />
        <Input aria-label="Email phụ huynh mới" type="email" placeholder="Email (không bắt buộc)" value={email} onChange={(event) => { setEmail(event.target.value); changed(); }} />
        <select aria-label="Quan hệ của phụ huynh mới" value={relationship} onChange={(event) => setRelationship(event.target.value as GuardianRelationship)}>{Object.entries(RELATIONSHIP_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select>
        <label className="flex min-h-11 items-center gap-2 text-sm font-semibold"><input type="checkbox" checked={isPrimary} onChange={(event) => setIsPrimary(event.target.checked)} /> Là người liên hệ chính</label>
        <Button type="submit" icon="done" disabled={isSubmitting}>{isSubmitting ? "Đang thêm…" : "Thêm và liên kết"}</Button>
      </form>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
    </div>
  );
}

export function StudentDetail({ studentId }: { studentId: string }) {
  const [tenantId, setTenantId] = useState<string>(); const [student, setStudent] = useState<Student>(); const [guardians, setGuardians] = useState<StudentGuardian[]>([]);
  const [fullName, setFullName] = useState(""); const [birthDate, setBirthDate] = useState(""); const [phone, setPhone] = useState(""); const [email, setEmail] = useState(""); const [note, setNote] = useState("");
  const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false); const toast = useToast();
  const [isArchiving, setIsArchiving] = useState(false); const [lastDay, setLastDay] = useState(""); const [isEditing, setIsEditing] = useState(false);
  const { membership, isLoading: isMembershipLoading } = useSelectedMembership();
  const canEdit = membership?.permissions.includes("student.update") ?? false;
  const canViewGuardians = membership?.permissions.includes("guardian.read") ?? false;
  const canManageGuardians = membership?.permissions.includes("guardian.manage") ?? false;

  const loadGuardians = useCallback(async (selectedTenantId?: string) => {
    const activeTenantId = selectedTenantId ?? tenantId;
    if (!activeTenantId) return;
    setGuardians(await listStudentGuardians(activeTenantId, studentId));
  }, [studentId, tenantId]);

  const load = useCallback(async () => {
    const selectedTenantId = getSelectedTenantId(); setIsLoading(true); setError(undefined);
    if (!selectedTenantId) { setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" })); setIsLoading(false); return; }
    setTenantId(selectedTenantId);
    try {
      const [studentData, guardianData] = await Promise.all([getStudent(selectedTenantId, studentId), canViewGuardians ? listStudentGuardians(selectedTenantId, studentId) : Promise.resolve([])]);
      setStudent(studentData); setGuardians(guardianData); setFullName(studentData.fullName); setBirthDate(studentData.birthDate ?? ""); setPhone(studentData.phone ?? ""); setEmail(studentData.email ?? ""); setNote(studentData.note ?? "");
    } catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [canViewGuardians, studentId]);
  useEffect(() => { if (isMembershipLoading) return; const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [isMembershipLoading, load]);

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (!tenantId || !student) return; setIsSubmitting(true); setError(undefined);
    try { const updated = await updateStudent(tenantId, student.id, { fullName: fullName.trim(), birthDate: birthDate || null, phone: phone.trim() || null, email: email.trim() || null, note: note.trim() || null, version: student.version }); setStudent(updated); setIsEditing(false); toast("Đã cập nhật hồ sơ học viên."); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }

  async function changeArchive(action: "archive" | "restore") {
    if (!tenantId || !student) return;
    setIsSubmitting(true); setError(undefined);
    try { const updated = await changeStudentArchiveStatus(tenantId, student.id, action, action === "archive" ? lastDay || undefined : undefined); setStudent(updated); setIsArchiving(false); toast(action === "archive" ? "Đã lưu trữ học viên và đóng các ghi danh." : "Đã khôi phục học viên."); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }

  if (isLoading) return <Spinner label="Đang tải hồ sơ học viên" />;
  if (!student || !tenantId) return error ? <ErrorNotice error={error} /> : null;
  const linkedIds = new Set(guardians.map(guardianIdOf));
  const canChange = canEdit && student.status === "ACTIVE";
  const notice = error ? isPlanLimitError(error) ? <PlanLimitNotice error={error} /> : <ErrorNotice error={error} /> : null;
  // Mở lại thì lấy giá trị đang lưu, bỏ phần gõ dở lần trước.
  function openEdit() {
    if (!student) return;
    setFullName(student.fullName); setBirthDate(student.birthDate ?? ""); setPhone(student.phone ?? ""); setEmail(student.email ?? ""); setNote(student.note ?? "");
    setError(undefined); setIsEditing(true);
  }
  return (
    <div>
      <PageHeader back={{ href: "/manage/students", label: "Danh sách học viên" }} title={student.fullName} meta="Hồ sơ học viên" actions={<>
        <Badge tone={student.status === "ACTIVE" ? "success" : "neutral"}>{student.status === "ACTIVE" ? "Đang hoạt động" : "Đã lưu trữ"}</Badge>
        {canChange ? <><IconButton icon="edit" label="Sửa hồ sơ" variant="secondary" onClick={openEdit} /><IconButton icon="archive" label="Lưu trữ" variant="danger" disabled={isSubmitting} onClick={() => { setError(undefined); setIsArchiving(true); }} /></> : null}
        {canEdit && student.status === "ARCHIVED" ? <IconButton icon="refresh" label="Khôi phục" variant="secondary" disabled={isSubmitting} onClick={() => void changeArchive("restore")} /> : null}
      </>} />
      {!isEditing && !isArchiving && notice ? <div className="mb-3">{notice}</div> : null}
      <Card className="p-4">
        <dl className="grid gap-3 text-sm sm:grid-cols-2">
          <div><dt className="text-muted">Ngày sinh</dt><dd className="mt-1">{student.birthDate ? formatDate(student.birthDate) : "Chưa có"}</dd></div>
          <div><dt className="text-muted">Số điện thoại</dt><dd className="mt-1">{student.phone || "Chưa có"}</dd></div>
          <div><dt className="text-muted">Email</dt><dd className="mt-1 break-all">{student.email || "Chưa có"}</dd></div>
          <div><dt className="text-muted">Ghi chú</dt><dd className="mt-1 whitespace-pre-wrap">{student.note || "—"}</dd></div>
        </dl>
      </Card>
      {isEditing ? (
        <Dialog title="Sửa hồ sơ học viên" onClose={() => { if (!isSubmitting) setIsEditing(false); }}>
          <form className="space-y-4" onSubmit={save}>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-fullName">Họ và tên</label><Input id="detail-fullName" required value={fullName} onChange={(event) => setFullName(event.target.value)} disabled={isSubmitting} /></div>
            <div className="grid gap-4 sm:grid-cols-2"><div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-birthDate">Ngày sinh</label><Input id="detail-birthDate" type="date" value={birthDate} onChange={(event) => setBirthDate(event.target.value)} disabled={isSubmitting} /></div><div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-phone">Số điện thoại</label><Input id="detail-phone" type="tel" value={phone} onChange={(event) => setPhone(event.target.value)} disabled={isSubmitting} /></div></div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-email">Email</label><Input id="detail-email" type="email" value={email} onChange={(event) => setEmail(event.target.value)} disabled={isSubmitting} /></div>
            <div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-note">Ghi chú</label><textarea id="detail-note" className="w-full" value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting} /></div>
            {notice}
            <Button type="submit" icon="save" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu thay đổi"}</Button>
          </form>
        </Dialog>
      ) : null}
      {isArchiving && student.status === "ACTIVE" ? (
        <Dialog variant="center" title={`Lưu trữ ${student.fullName}`} onClose={() => { if (!isSubmitting) setIsArchiving(false); }}>
          <p className="text-sm">Học viên nghỉ học: mọi ghi danh còn mở sẽ đóng vào ngày học cuối. Học phí các buổi đến ngày đó vẫn được tính.</p>
          <label className="mt-3 block text-sm font-semibold">Ngày học cuối (để trống là hôm nay)<Input className="mt-1" type="date" value={lastDay} onChange={(event) => setLastDay(event.target.value)} /></label>
          {notice ? <div className="mt-3">{notice}</div> : null}
          <div className="mt-4 flex flex-wrap gap-3"><Button variant="danger" onClick={() => void changeArchive("archive")} disabled={isSubmitting}>Xác nhận lưu trữ</Button><Button variant="secondary" onClick={() => setIsArchiving(false)} disabled={isSubmitting}>Bỏ qua</Button></div>
        </Dialog>
      ) : null}
      {canViewGuardians ? <section className="mt-6" aria-labelledby="guardian-heading"><div className="flex flex-wrap items-center justify-between gap-2"><h2 id="guardian-heading">Người giám hộ</h2>{student.status === "ACTIVE" && canManageGuardians ? <div className="flex flex-wrap gap-2"><ActionLayer label="Thêm người giám hộ mới" icon="userPlus">{(close) => <GuardianCreator tenantId={tenantId} studentId={student.id} onChanged={() => loadGuardians()} onDone={close} />}</ActionLayer><ActionLayer label="Liên kết người giám hộ" icon="search">{() => <GuardianLinker tenantId={tenantId} studentId={student.id} linkedIds={linkedIds} onChanged={() => loadGuardians()} />}</ActionLayer></div> : null}</div><p className="mt-1 text-sm text-muted">{canManageGuardians ? "Quản lý liên kết, người liên hệ chính và quyền vào Learning Portal." : "Bạn xem được thông tin liên hệ; việc sửa cần quyền “Sửa phụ huynh”."}</p><div className="mt-4 grid gap-4">{guardians.length === 0 ? <Alert>Học viên chưa liên kết người giám hộ.</Alert> : guardians.map((guardian) => <GuardianCard key={guardianIdOf(guardian)} tenantId={tenantId} studentId={student.id} guardian={guardian} canManage={canManageGuardians} onChanged={() => loadGuardians()} />)}</div></section> : null}
      {student.status === "ACTIVE" && canEdit ? <StudentCheckInCard tenantId={tenantId} studentId={student.id} /> : null}
    </div>
  );
}
