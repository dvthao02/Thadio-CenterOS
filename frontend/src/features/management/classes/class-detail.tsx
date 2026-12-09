"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, buttonClass, IconButton, IconLink } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Icon } from "@/components/ui/icon";
import { Input } from "@/components/ui/input";
import { ActionLayer, DrawerLink } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatDate, formatTimeRange, formatVndAmount } from "@/lib/utils";
import {
  assignEnrollmentFeePolicy, assignTeacher, cancelClassSession, changeClassroomStatus, createClassSession,
  createEnrollment, endEnrollment, getClassroom, listActiveFeePolicies, listClassEnrollments, listClassSessions,
  listClassTeachers, listTeachers, removeTeacher,
} from "@/services/class-service";
import { listStudents } from "@/services/student-service";
import type { Student } from "@/types/student";
import type { Classroom, ClassSession, Enrollment, FeePolicy, TeacherAssignment, TeacherSummary } from "@/types/management";

import { feePolicyTypeDescription } from "../finance/finance-presenter";
import { StudentDetail } from "../students/student-detail";
import { CLASSROOM_STATUS_LABELS } from "./classroom-presenter";

function TeachersPanel({ tenantId, classId, initial, canAssign, onChanged }: { tenantId: string; classId: string; initial: TeacherAssignment[]; canAssign: boolean; onChanged: () => Promise<void> }) {
  const [all, setAll] = useState<TeacherSummary[]>([]); const [teacherId, setTeacherId] = useState(""); const [error, setError] = useState<unknown>();
  const [removing, setRemoving] = useState<TeacherAssignment>();
  useEffect(() => { if (canAssign) listTeachers(tenantId).then((value) => setAll(value.items)).catch(setError); }, [canAssign, tenantId]);
  async function assign(close: () => void) { if (!teacherId) return; setError(undefined); try { await assignTeacher(tenantId, classId, teacherId); setTeacherId(""); close(); await onChanged(); } catch (reason) { setError(reason); } }
  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-2">
        <h2>Giáo viên phụ trách</h2>
        {canAssign ? (
          <ActionLayer label="Phân công" icon="userPlus" title="Phân công giáo viên">{(close) => (
            <div className="grid gap-3">
              <select aria-label="Chọn giáo viên" value={teacherId} onChange={(event) => setTeacherId(event.target.value)}>
                <option value="">Chọn giáo viên</option>
                {all.filter((teacher) => !initial.some((item) => item.teacherId === teacher.id)).map((teacher) => <option key={teacher.id} value={teacher.id}>{teacher.fullName}</option>)}
              </select>
              {error ? <ErrorNotice error={error} /> : null}
              <div><Button icon="done" onClick={() => void assign(close)} disabled={!teacherId}>Phân công</Button></div>
            </div>
          )}</ActionLayer>
        ) : null}
      </div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-3 space-y-2">
        {initial.length === 0 ? <Alert>Chưa phân công giáo viên.</Alert> : initial.map((item) => (
          <div key={item.teacherId} className="flex items-center justify-between rounded-control border border-line p-3">
            <span className="font-semibold">{item.fullName}</span>
            {canAssign ? <IconButton icon="userMinus" label="Gỡ" onClick={() => setRemoving(item)} /> : null}
          </div>
        ))}
      </div>
      {removing ? (
        <ConfirmDialog title={`Gỡ ${removing.fullName}`} confirmLabel="Gỡ khỏi lớp" tone="danger" onCancel={() => setRemoving(undefined)} onConfirm={async () => { await removeTeacher(tenantId, classId, removing.teacherId); setRemoving(undefined); await onChanged(); }}>
          Gỡ giáo viên khỏi lớp này?
        </ConfirmDialog>
      ) : null}
    </Card>
  );
}

function EnrollmentFeeSelector({ tenantId, classId, enrollment, policies }: { tenantId: string; classId: string; enrollment: Enrollment; policies: FeePolicy[] }) {
  const [policyId, setPolicyId] = useState(""); const [effectiveFrom, setEffectiveFrom] = useState(""); const [message, setMessage] = useState(""); const [error, setError] = useState<unknown>();
  async function assign() { if (!policyId) return; setError(undefined); setMessage(""); try { await assignEnrollmentFeePolicy(tenantId, classId, enrollment.id, policyId, effectiveFrom || undefined); setMessage("Đã gán chính sách học phí."); } catch (reason) { setError(reason); } }
  return (
    <ActionLayer label="Gán học phí" icon="tag" iconOnly title={`Học phí của ${enrollment.studentName}`}>{() => (
      <div className="grid gap-3">
        <select aria-label={`Chính sách cho ${enrollment.studentName}`} value={policyId} onChange={(event) => setPolicyId(event.target.value)}>
          <option value="">Chọn chính sách</option>
          {policies.map((policy) => <option key={policy.id} value={policy.id}>{policy.name} · {feePolicyTypeDescription(policy)} · {formatVndAmount(policy.amount)}</option>)}
        </select>
        <label className="grid gap-1 text-sm font-semibold">Ngày áp dụng<Input type="date" min={enrollment.effectiveFrom} value={effectiveFrom} onChange={(event) => setEffectiveFrom(event.target.value)} /></label>
        {message ? <Alert tone="success">{message}</Alert> : null}
        {error ? <ErrorNotice error={error} /> : null}
        <div><Button icon="done" disabled={!policyId} onClick={() => void assign()}>Gán</Button></div>
      </div>
    )}</ActionLayer>
  );
}

function EnrollmentsPanel({ tenantId, classId, items, policies, canEnroll, canAssignFee, onChanged }: { tenantId: string; classId: string; items: Enrollment[]; policies: FeePolicy[]; canEnroll: boolean; canAssignFee: boolean; onChanged: () => Promise<void> }) {
  const [query, setQuery] = useState(""); const [results, setResults] = useState<Student[]>([]); const [effectiveFrom, setEffectiveFrom] = useState(""); const [error, setError] = useState<unknown>();
  const [ending, setEnding] = useState<Enrollment>(); const [endsOn, setEndsOn] = useState("");
  const [viewing, setViewing] = useState<Enrollment>();
  async function search(event: FormEvent) { event.preventDefault(); setError(undefined); try { setResults((await listStudents(tenantId, { status: "ACTIVE", q: query, size: 20 })).items); } catch (reason) { setError(reason); } }
  async function enroll(studentId: string) { setError(undefined); try { await createEnrollment(tenantId, classId, studentId, effectiveFrom || undefined); setResults([]); await onChanged(); } catch (reason) { setError(reason); } }
  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-2">
        <h2>Học viên đang ghi danh</h2>
        {canEnroll ? (
          <ActionLayer label="Ghi danh học viên" icon="userPlus">{() => (
            <form onSubmit={search}>
              <div className="grid gap-2">
                <Input aria-label="Tìm học viên để ghi danh" required placeholder="Nhập tên học viên" value={query} onChange={(event) => setQuery(event.target.value)} />
                <label className="grid gap-1 text-sm font-semibold">Ngày bắt đầu ghi danh<Input type="date" value={effectiveFrom} onChange={(event) => setEffectiveFrom(event.target.value)} /></label>
                <div><Button type="submit" icon="search">Tìm</Button></div>
              </div>
              {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
              {results.length ? (
                <div className="mt-3 divide-y divide-line">
                  {results.filter((student) => !items.some((item) => item.studentId === student.id && item.status === "ACTIVE")).map((student) => (
                    <div className="flex items-center justify-between gap-2 py-2" key={student.id}>
                      <span>{student.fullName}</span>
                      <Button variant="secondary" size="sm" icon="plus" onClick={() => void enroll(student.id)}>Ghi danh</Button>
                    </div>
                  ))}
                </div>
              ) : null}
            </form>
          )}</ActionLayer>
        ) : null}
      </div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-3 space-y-2">
        {items.length === 0 ? <Alert>Chưa có học viên đang ghi danh.</Alert> : items.map((item) => (
          <div key={item.id} className="flex flex-wrap items-center justify-between gap-3 rounded-control border border-line p-3">
            <div>
              <DrawerLink className="font-semibold text-primary-strong hover:underline" href={`/manage/students/${item.studentId}`} onOpen={() => setViewing(item)}>{item.studentName}</DrawerLink>
              <p className="mt-1 text-sm text-muted">Từ {formatDate(item.effectiveFrom)}</p>
            </div>
            {item.status === "ACTIVE" ? (
              <div className="flex gap-1">
                {canAssignFee ? <EnrollmentFeeSelector tenantId={tenantId} classId={classId} enrollment={item} policies={policies} /> : null}
                {canEnroll ? <IconButton icon="userMinus" label="Kết thúc ghi danh" variant="danger" onClick={() => { setEndsOn(""); setEnding(item); }} /> : null}
              </div>
            ) : null}
          </div>
        ))}
      </div>
      {viewing ? (
        <Dialog size="wide" title={viewing.studentName} fullHref={`/manage/students/${viewing.studentId}`} onClose={() => { setViewing(undefined); void onChanged(); }}>
          <StudentDetail studentId={viewing.studentId} />
        </Dialog>
      ) : null}
      {ending ? (
        <ConfirmDialog title={`Kết thúc ghi danh: ${ending.studentName}`} confirmLabel="Kết thúc ghi danh" tone="danger" onCancel={() => setEnding(undefined)} onConfirm={async () => { await endEnrollment(tenantId, classId, ending.id, endsOn || undefined); setEnding(undefined); await onChanged(); }}>
          <label className="grid gap-1 font-semibold">Ngày kết thúc (để trống là hôm nay)<Input type="date" value={endsOn} onChange={(event) => setEndsOn(event.target.value)} /></label>
        </ConfirmDialog>
      ) : null}
    </Card>
  );
}

function SessionsPanel({ tenantId, classId, items, canSchedule, canAttend, onChanged }: { tenantId: string; classId: string; items: ClassSession[]; canSchedule: boolean; canAttend: boolean; onChanged: () => Promise<void> }) {
  const [date, setDate] = useState(""); const [startTime, setStartTime] = useState(""); const [endTime, setEndTime] = useState(""); const [note, setNote] = useState(""); const [error, setError] = useState<unknown>();
  const [cancelling, setCancelling] = useState<ClassSession>(); const [cancelReason, setCancelReason] = useState("");
  async function create(event: FormEvent, close: () => void) { event.preventDefault(); setError(undefined); try { await createClassSession(tenantId, classId, { date, startTime, endTime, note: note.trim() || undefined }); setDate(""); setStartTime(""); setEndTime(""); setNote(""); close(); await onChanged(); } catch (reason) { setError(reason); } }
  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-2">
        <h2>Lịch buổi học</h2>
        {canSchedule ? (
          <ActionLayer label="Tạo buổi" icon="plus">{(close) => (
            <form className="grid gap-3" onSubmit={(event) => void create(event, close)}>
              <Input aria-label="Ngày học" required type="date" value={date} onChange={(event) => setDate(event.target.value)} />
              <div className="grid grid-cols-2 gap-3">
                <Input aria-label="Giờ bắt đầu" required type="time" value={startTime} onChange={(event) => setStartTime(event.target.value)} />
                <Input aria-label="Giờ kết thúc" required type="time" value={endTime} onChange={(event) => setEndTime(event.target.value)} />
              </div>
              <Input aria-label="Ghi chú buổi học" placeholder="Ghi chú (không bắt buộc)" value={note} onChange={(event) => setNote(event.target.value)} />
              {error ? <ErrorNotice error={error} /> : null}
              <div><Button type="submit" icon="done">Tạo buổi</Button></div>
            </form>
          )}</ActionLayer>
        ) : null}
      </div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-3 space-y-2">
        {items.length === 0 ? <Alert>Chưa có buổi học.</Alert> : items.map((item) => (
          <div key={item.id} className="flex flex-wrap items-center justify-between gap-3 rounded-control border border-line p-3">
            <div>
              <p className="font-semibold">{formatDate(item.date)} · {formatTimeRange(item.startTime, item.endTime)}</p>
              <p className="mt-1 text-sm text-muted">{item.status === "SCHEDULED" ? "Sắp diễn ra" : item.status === "COMPLETED" ? "Đã chốt" : `Đã hủy${item.cancelReason ? `: ${item.cancelReason}` : ""}`}</p>
            </div>
            <div className="flex gap-1">
              {item.status !== "CANCELLED" && canAttend ? <Link className={buttonClass("primary", "sm")} href={`/manage/classes/${classId}/sessions/${item.id}/attendance`}><Icon name="check" />Điểm danh</Link> : null}
              {item.status === "SCHEDULED" && canSchedule ? <IconButton icon="ban" label="Hủy buổi" variant="danger" onClick={() => { setCancelReason(item.cancelReason ?? ""); setCancelling(item); }} /> : null}
            </div>
          </div>
        ))}
      </div>
      {cancelling ? (
        <ConfirmDialog title={`Hủy buổi ${formatDate(cancelling.date)}`} confirmLabel="Hủy buổi" tone="danger" onCancel={() => setCancelling(undefined)} onConfirm={async () => { await cancelClassSession(tenantId, classId, cancelling.id, cancelReason); setCancelling(undefined); await onChanged(); }}>
          <label className="grid gap-1 font-semibold">Lý do hủy buổi học<Input value={cancelReason} onChange={(event) => setCancelReason(event.target.value)} /></label>
        </ConfirmDialog>
      ) : null}
    </Card>
  );
}

function FinishClassAction({ tenantId, classId, onFinished }: { tenantId: string; classId: string; onFinished: (classroom: Classroom) => Promise<void> }) {
  const [isOpen, setIsOpen] = useState(false); const [lastDay, setLastDay] = useState(""); const [error, setError] = useState<unknown>(); const [isSubmitting, setIsSubmitting] = useState(false);
  async function finish(event: FormEvent) { event.preventDefault(); setIsSubmitting(true); setError(undefined); try { await onFinished(await changeClassroomStatus(tenantId, classId, "COMPLETED", lastDay || undefined)); } catch (reason) { setError(reason); } finally { setIsSubmitting(false); } }
  return (
    <>
      <IconButton icon="archive" label="Kết thúc lớp" variant="danger" onClick={() => setIsOpen(true)} />
      {isOpen ? (
        <Dialog variant="center" title="Kết thúc lớp" onClose={() => setIsOpen(false)}>
          <p className="text-sm">Mọi ghi danh còn mở sẽ đóng vào ngày học cuối. Học phí các buổi đến ngày đó vẫn được tính.</p>
          <form className="mt-3 grid gap-3" onSubmit={finish}>
            <label className="grid gap-1 text-sm font-semibold">Ngày học cuối (để trống là hôm nay)<Input type="date" value={lastDay} onChange={(event) => setLastDay(event.target.value)} /></label>
            {error ? <ErrorNotice error={error} /> : null}
            <div className="flex gap-3"><Button type="submit" variant="danger" disabled={isSubmitting}>{isSubmitting ? "Đang kết thúc…" : "Xác nhận kết thúc"}</Button><Button variant="secondary" onClick={() => setIsOpen(false)}>Bỏ qua</Button></div>
          </form>
        </Dialog>
      ) : null}
    </>
  );
}

export function ClassDetail({ classId }: { classId: string }) {
  const [tenantId, setTenantId] = useState(""); const [classroom, setClassroom] = useState<Classroom>(); const [teachers, setTeachers] = useState<TeacherAssignment[]>([]); const [enrollments, setEnrollments] = useState<Enrollment[]>([]); const [sessions, setSessions] = useState<ClassSession[]>([]); const [policies, setPolicies] = useState<FeePolicy[]>([]); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true);
  const { membership, isLoading: isMembershipLoading } = useSelectedMembership();
  const can = useCallback((permission: string) => membership?.permissions.includes(permission) ?? false, [membership]);
  const load = useCallback(async (selectedTenantId?: string) => { const activeTenantId = selectedTenantId || tenantId; if (!activeTenantId) return; setError(undefined); try { const [classData, teacherData, enrollmentData, sessionData, policyData] = await Promise.all([getClassroom(activeTenantId, classId), listClassTeachers(activeTenantId, classId), listClassEnrollments(activeTenantId, classId), listClassSessions(activeTenantId, classId), can("tuition.read") ? listActiveFeePolicies(activeTenantId) : Promise.resolve({ items: [] as FeePolicy[] })]); setClassroom(classData); setTeachers(teacherData); setEnrollments(enrollmentData); setSessions(sessionData.items); setPolicies(policyData.items); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [can, classId, tenantId]);
  useEffect(() => { if (isMembershipLoading) return; const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" })); setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [isMembershipLoading, load]);
  async function activate() { if (!classroom) return; try { setClassroom(await changeClassroomStatus(tenantId, classId, "ACTIVE")); } catch (reason) { setError(reason); } }
  if (isLoading) return <Spinner label="Đang tải chi tiết lớp" />;
  if (!classroom || error) return error ? <ErrorNotice error={error} /> : null;
  return <div><PageHeader back={{ href: "/manage/classes", label: "Danh sách lớp" }} title={classroom.name} meta={classroom.subject || "Chưa ghi môn học"} actions={<>{classroom.status === "DRAFT" && can("class.manage") ? <Button size="sm" icon="done" onClick={() => void activate()}>Kích hoạt lớp</Button> : <Badge tone={classroom.status === "ACTIVE" ? "success" : "neutral"}>{CLASSROOM_STATUS_LABELS[classroom.status]}</Badge>}{can("tuition.manage") && classroom.status === "ACTIVE" ? <IconLink icon="invoice" label="Lập hóa đơn cho lớp" variant="secondary" href={`/manage/invoices?classId=${classId}`} /> : null}{classroom.status === "ACTIVE" && can("class.manage") ? <FinishClassAction tenantId={tenantId} classId={classId} onFinished={async (next) => { setClassroom(next); await load(); }} /> : null}</>} /><div className="grid gap-3 lg:grid-cols-2"><TeachersPanel tenantId={tenantId} classId={classId} initial={teachers} canAssign={can("class.manage") && can("teacher.read")} onChanged={() => load()} /><SessionsPanel tenantId={tenantId} classId={classId} items={sessions} canSchedule={can("schedule.manage")} canAttend={can("attendance.read")} onChanged={() => load()} /></div><div className="mt-3"><EnrollmentsPanel tenantId={tenantId} classId={classId} items={enrollments} policies={policies} canEnroll={can("enrollment.manage")} canAssignFee={can("tuition.manage")} onChanged={() => load()} /></div></div>;
}
