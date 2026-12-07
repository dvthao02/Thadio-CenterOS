"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import {
  changeStudentArchiveStatus,
  getGuardianAccount,
  getStudent,
  grantGuardianAccount,
  linkGuardian,
  listGuardians,
  listStudentGuardians,
  revokeGuardianAccount,
  revokeGuardianLink,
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

function GuardianAccountPanel({ tenantId, guardianId }: { tenantId: string; guardianId: string }) {
  const [account, setAccount] = useState<GuardianAccount>();
  const [identifier, setIdentifier] = useState(""); const [displayName, setDisplayName] = useState(""); const [initialPassword, setInitialPassword] = useState("");
  const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false);

  const load = useCallback(async () => { setIsLoading(true); setError(undefined); try { setAccount(await getGuardianAccount(tenantId, guardianId)); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [guardianId, tenantId]);
  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);

  async function grant(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setIsSubmitting(true); setError(undefined);
    try { setAccount(await grantGuardianAccount(tenantId, guardianId, { identifier: identifier.trim(), displayName: displayName.trim() || undefined, initialPassword: initialPassword || undefined })); setIdentifier(""); setDisplayName(""); setInitialPassword(""); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }

  async function revoke() {
    if (!window.confirm("Thu hồi quyền truy cập Learning Portal của người giám hộ này?")) return;
    setIsSubmitting(true); setError(undefined);
    try { setAccount(await revokeGuardianAccount(tenantId, guardianId)); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }

  return (
    <div className="mt-4 rounded-xl border border-slate-200 bg-slate-50 p-4">
      <h4 className="font-bold">Tài khoản phụ huynh</h4>
      {isLoading ? <div className="mt-3"><Spinner label="Đang kiểm tra tài khoản" /></div> : null}
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!isLoading && account?.linked ? (
        <div className="mt-3"><Alert tone="success">Đã cấp tài khoản cho {account.displayName || account.email || account.phone || "người giám hộ"}.</Alert><Button className="mt-3" variant="danger" onClick={() => void revoke()} disabled={isSubmitting}>{isSubmitting ? "Đang thu hồi…" : "Thu hồi tài khoản"}</Button></div>
      ) : null}
      {!isLoading && account && !account.linked ? (
        <form className="mt-3 space-y-3" onSubmit={grant}>
          <div><label className="mb-1 block text-sm font-semibold" htmlFor={`identifier-${guardianId}`}>Email hoặc số điện thoại</label><Input id={`identifier-${guardianId}`} required value={identifier} onChange={(event) => setIdentifier(event.target.value)} disabled={isSubmitting} /></div>
          <div><label className="mb-1 block text-sm font-semibold" htmlFor={`display-name-${guardianId}`}>Tên hiển thị (không bắt buộc)</label><Input id={`display-name-${guardianId}`} value={displayName} onChange={(event) => setDisplayName(event.target.value)} disabled={isSubmitting} /></div>
          <div><label className="mb-1 block text-sm font-semibold" htmlFor={`password-${guardianId}`}>Mật khẩu khởi tạo</label><Input id={`password-${guardianId}`} type="password" autoComplete="new-password" minLength={8} value={initialPassword} onChange={(event) => setInitialPassword(event.target.value)} disabled={isSubmitting} /><p className="mt-1 text-xs text-slate-500">Bắt buộc khi định danh chưa có tài khoản. Hãy trao riêng và yêu cầu phụ huynh đổi ngay.</p></div>
          <Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang cấp…" : "Cấp tài khoản"}</Button>
        </form>
      ) : null}
    </div>
  );
}

function GuardianCard({ tenantId, studentId, guardian, onChanged }: { tenantId: string; studentId: string; guardian: StudentGuardian; onChanged: () => Promise<void> }) {
  const [error, setError] = useState<unknown>(); const [isSubmitting, setIsSubmitting] = useState(false);
  const guardianId = guardianIdOf(guardian);
  async function setPrimary() {
    setIsSubmitting(true); setError(undefined);
    try { await linkGuardian(tenantId, studentId, guardianId, guardian.relationship, true); await onChanged(); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }
  async function revoke() {
    if (!window.confirm(`Gỡ liên kết với ${guardian.fullName}?`)) return;
    setIsSubmitting(true); setError(undefined);
    try { await revokeGuardianLink(tenantId, studentId, guardianId); await onChanged(); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }
  return (
    <Card className="p-5">
      <div className="flex flex-wrap items-start justify-between gap-3"><div><p className="font-bold">{guardian.fullName}</p><p className="mt-1 text-sm text-slate-600">{RELATIONSHIP_LABELS[guardian.relationship]} · {guardian.phone || guardian.email || "Chưa có liên hệ"}</p></div>{guardian.isPrimary ? <span className="rounded-full bg-cyan-50 px-2 py-1 text-xs font-bold text-cyan-800">Người chính</span> : null}</div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-4 flex flex-wrap gap-2">{!guardian.isPrimary ? <Button variant="secondary" onClick={() => void setPrimary()} disabled={isSubmitting}>Đặt làm người chính</Button> : null}<Button variant="danger" onClick={() => void revoke()} disabled={isSubmitting}>Gỡ liên kết</Button></div>
      <GuardianAccountPanel tenantId={tenantId} guardianId={guardianId} />
    </Card>
  );
}

function GuardianLinker({ tenantId, studentId, linkedIds, onChanged }: { tenantId: string; studentId: string; linkedIds: Set<string>; onChanged: () => Promise<void> }) {
  const [query, setQuery] = useState(""); const [results, setResults] = useState<Guardian[]>([]); const [relationship, setRelationship] = useState<GuardianRelationship>("OTHER"); const [isPrimary, setIsPrimary] = useState(false);
  const [error, setError] = useState<unknown>(); const [isSearching, setIsSearching] = useState(false); const [linkingId, setLinkingId] = useState<string>();
  async function search(event: FormEvent<HTMLFormElement>) { event.preventDefault(); setIsSearching(true); setError(undefined); try { setResults((await listGuardians(tenantId, query.trim())).items); } catch (reason) { setError(reason); } finally { setIsSearching(false); } }
  async function link(guardian: Guardian) { setLinkingId(guardian.id); setError(undefined); try { await linkGuardian(tenantId, studentId, guardian.id, relationship, isPrimary); await onChanged(); setResults((current) => current.filter((item) => item.id !== guardian.id)); } catch (reason) { setError(reason); } finally { setLinkingId(undefined); } }
  return (
    <Card className="p-5"><h3 className="text-lg font-black">Liên kết người giám hộ</h3><p className="mt-1 text-sm text-slate-600">Tìm hồ sơ người giám hộ đang hoạt động rồi chọn mối quan hệ.</p>
      <form className="mt-4 flex flex-col gap-2 sm:flex-row" onSubmit={search}><div className="flex-1"><label className="sr-only" htmlFor="guardian-query">Tên, email hoặc số điện thoại</label><Input id="guardian-query" required placeholder="Tên, email hoặc số điện thoại" value={query} onChange={(event) => setQuery(event.target.value)} /></div><Button type="submit" disabled={isSearching}>{isSearching ? "Đang tìm…" : "Tìm người giám hộ"}</Button></form>
      <div className="mt-3 grid gap-3 sm:grid-cols-2"><div><label className="mb-1 block text-sm font-semibold" htmlFor="relationship">Quan hệ</label><select id="relationship" className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3" value={relationship} onChange={(event) => setRelationship(event.target.value as GuardianRelationship)}>{Object.entries(RELATIONSHIP_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></div><label className="flex min-h-11 items-center gap-2 self-end rounded-xl border border-slate-200 px-3 text-sm font-semibold"><input type="checkbox" checked={isPrimary} onChange={(event) => setIsPrimary(event.target.checked)} /> Đặt làm người chính</label></div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {results.length ? <div className="mt-4 divide-y divide-slate-200 rounded-xl border border-slate-200">{results.map((guardian) => <div key={guardian.id} className="flex items-center justify-between gap-3 p-3"><div><p className="font-semibold">{guardian.fullName}</p><p className="text-xs text-slate-500">{guardian.phone || guardian.email || "Chưa có liên hệ"}</p></div><Button variant="secondary" disabled={linkedIds.has(guardian.id) || linkingId === guardian.id} onClick={() => void link(guardian)}>{linkedIds.has(guardian.id) ? "Đã liên kết" : linkingId === guardian.id ? "Đang liên kết…" : "Liên kết"}</Button></div>)}</div> : null}
    </Card>
  );
}

export function StudentDetail({ studentId }: { studentId: string }) {
  const [tenantId, setTenantId] = useState<string>(); const [student, setStudent] = useState<Student>(); const [guardians, setGuardians] = useState<StudentGuardian[]>([]);
  const [fullName, setFullName] = useState(""); const [birthDate, setBirthDate] = useState(""); const [phone, setPhone] = useState(""); const [email, setEmail] = useState(""); const [note, setNote] = useState("");
  const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false); const [success, setSuccess] = useState("");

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
      const [studentData, guardianData] = await Promise.all([getStudent(selectedTenantId, studentId), listStudentGuardians(selectedTenantId, studentId)]);
      setStudent(studentData); setGuardians(guardianData); setFullName(studentData.fullName); setBirthDate(studentData.birthDate ?? ""); setPhone(studentData.phone ?? ""); setEmail(studentData.email ?? ""); setNote(studentData.note ?? "");
    } catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [studentId]);
  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (!tenantId || !student) return; setIsSubmitting(true); setError(undefined); setSuccess("");
    try { const updated = await updateStudent(tenantId, student.id, { fullName: fullName.trim(), birthDate: birthDate || null, phone: phone.trim() || null, email: email.trim() || null, note: note.trim() || null, version: student.version }); setStudent(updated); setSuccess("Đã cập nhật hồ sơ học viên."); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }

  async function changeArchive(action: "archive" | "restore") {
    if (!tenantId || !student) return;
    if (action === "archive" && !window.confirm("Lưu trữ học viên này? Hồ sơ sẽ không còn dùng cho nghiệp vụ mới.")) return;
    setIsSubmitting(true); setError(undefined); setSuccess("");
    try { const updated = await changeStudentArchiveStatus(tenantId, student.id, action); setStudent(updated); setSuccess(action === "archive" ? "Đã lưu trữ học viên." : "Đã khôi phục học viên."); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }

  if (isLoading) return <Spinner label="Đang tải hồ sơ học viên" />;
  if (!student || !tenantId) return error ? <ErrorNotice error={error} /> : null;
  const linkedIds = new Set(guardians.map(guardianIdOf));
  return (
    <div className="mx-auto max-w-5xl">
      <Link className="text-sm font-bold text-cyan-800 hover:underline" href="/manage/students">← Danh sách học viên</Link>
      <div className="mt-4 flex flex-wrap items-start justify-between gap-3"><div><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Hồ sơ học viên</p><h1 className="mt-1 text-3xl font-black">{student.fullName}</h1></div><span className={`rounded-full px-3 py-1 text-sm font-bold ${student.status === "ACTIVE" ? "bg-emerald-50 text-emerald-800" : "bg-slate-200 text-slate-700"}`}>{student.status === "ACTIVE" ? "Đang hoạt động" : "Đã lưu trữ"}</span></div>
      <Card className="mt-6 p-5 sm:p-7"><form className="space-y-5" onSubmit={save}><div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-fullName">Họ và tên</label><Input id="detail-fullName" required value={fullName} onChange={(event) => setFullName(event.target.value)} disabled={isSubmitting || student.status === "ARCHIVED"} /></div><div className="grid gap-4 sm:grid-cols-2"><div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-birthDate">Ngày sinh</label><Input id="detail-birthDate" type="date" value={birthDate} onChange={(event) => setBirthDate(event.target.value)} disabled={isSubmitting || student.status === "ARCHIVED"} /></div><div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-phone">Số điện thoại</label><Input id="detail-phone" type="tel" value={phone} onChange={(event) => setPhone(event.target.value)} disabled={isSubmitting || student.status === "ARCHIVED"} /></div></div><div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-email">Email</label><Input id="detail-email" type="email" value={email} onChange={(event) => setEmail(event.target.value)} disabled={isSubmitting || student.status === "ARCHIVED"} /></div><div><label className="mb-1 block text-sm font-semibold" htmlFor="detail-note">Ghi chú</label><textarea id="detail-note" className="min-h-24 w-full rounded-xl border border-slate-300 p-3" value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting || student.status === "ARCHIVED"} /></div>{error ? isPlanLimitError(error) ? <PlanLimitNotice error={error} /> : <ErrorNotice error={error} /> : null}{success ? <Alert tone="success">{success}</Alert> : null}<div className="flex flex-wrap gap-3">{student.status === "ACTIVE" ? <><Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu thay đổi"}</Button><Button variant="danger" onClick={() => void changeArchive("archive")} disabled={isSubmitting}>Lưu trữ</Button></> : <Button onClick={() => void changeArchive("restore")} disabled={isSubmitting}>Khôi phục</Button>}</div></form></Card>
      <section className="mt-8" aria-labelledby="guardian-heading"><h2 id="guardian-heading" className="text-2xl font-black">Người giám hộ</h2><p className="mt-1 text-sm text-slate-600">Quản lý liên kết, người liên hệ chính và quyền vào Learning Portal.</p><div className="mt-4 grid gap-4">{guardians.length === 0 ? <Alert>Học viên chưa liên kết người giám hộ.</Alert> : guardians.map((guardian) => <GuardianCard key={guardianIdOf(guardian)} tenantId={tenantId} studentId={student.id} guardian={guardian} onChanged={() => loadGuardians()} />)}{student.status === "ACTIVE" ? <GuardianLinker tenantId={tenantId} studentId={student.id} linkedIds={linkedIds} onChanged={() => loadGuardians()} /> : null}</div></section>
      {student.status === "ACTIVE" ? <StudentCheckInCard tenantId={tenantId} studentId={student.id} /> : null}
    </div>
  );
}
