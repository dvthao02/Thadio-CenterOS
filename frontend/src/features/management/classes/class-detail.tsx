"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, buttonClass } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatDate, formatVndAmount } from "@/lib/utils";
import {
  assignEnrollmentFeePolicy, assignTeacher, cancelClassSession, changeClassroomStatus, createClassSession,
  createEnrollment, endEnrollment, getClassroom, listActiveFeePolicies, listClassEnrollments, listClassSessions,
  listClassTeachers, listTeachers, removeTeacher,
} from "@/services/class-service";
import { listStudents } from "@/services/student-service";
import type { Student } from "@/types/student";
import type { Classroom, ClassSession, Enrollment, FeePolicy, TeacherAssignment, TeacherSummary } from "@/types/management";

import { feePolicyTypeDescription } from "../finance/finance-presenter";
import { CLASSROOM_STATUS_LABELS } from "./classroom-presenter";

function TeachersPanel({ tenantId, classId, initial, onChanged }: { tenantId: string; classId: string; initial: TeacherAssignment[]; onChanged: () => Promise<void> }) {
  const [all, setAll] = useState<TeacherSummary[]>([]); const [teacherId, setTeacherId] = useState(""); const [error, setError] = useState<unknown>();
  useEffect(() => { listTeachers(tenantId).then((value) => setAll(value.items)).catch(setError); }, [tenantId]);
  async function assign() { if (!teacherId) return; try { await assignTeacher(tenantId, classId, teacherId); setTeacherId(""); await onChanged(); } catch (reason) { setError(reason); } }
  async function remove(id: string) { if (!window.confirm("Gỡ giáo viên khỏi lớp này?")) return; try { await removeTeacher(tenantId, classId, id); await onChanged(); } catch (reason) { setError(reason); } }
  return <Card className="p-4"><h2>Giáo viên phụ trách</h2>{error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}<div className="mt-3 space-y-2">{initial.length === 0 ? <Alert>Chưa phân công giáo viên.</Alert> : initial.map((item) => <div key={item.teacherId} className="flex items-center justify-between rounded-control border border-line p-3"><span className="font-semibold">{item.fullName}</span><Button variant="ghost" onClick={() => void remove(item.teacherId)}>Gỡ</Button></div>)}</div><div className="mt-4 flex gap-2"><select aria-label="Chọn giáo viên" className="min-w-0 flex-1" value={teacherId} onChange={(event) => setTeacherId(event.target.value)}><option value="">Chọn giáo viên</option>{all.filter((teacher) => !initial.some((item) => item.teacherId === teacher.id)).map((teacher) => <option key={teacher.id} value={teacher.id}>{teacher.fullName}</option>)}</select><Button onClick={() => void assign()} disabled={!teacherId}>Phân công</Button></div></Card>;
}

function EnrollmentFeeSelector({ tenantId, classId, enrollment, policies }: { tenantId: string; classId: string; enrollment: Enrollment; policies: FeePolicy[] }) {
  const [policyId, setPolicyId] = useState(""); const [effectiveFrom, setEffectiveFrom] = useState(""); const [message, setMessage] = useState(""); const [error, setError] = useState<unknown>();
  async function assign() { if (!policyId) return; setError(undefined); try { await assignEnrollmentFeePolicy(tenantId, classId, enrollment.id, policyId, effectiveFrom || undefined); setMessage("Đã gán chính sách học phí."); } catch (reason) { setError(reason); } }
  return <div className="mt-3 rounded-control bg-subtle p-3"><p className="text-xs font-semibold uppercase text-muted">Học phí</p><div className="mt-2 grid gap-2 sm:grid-cols-[1fr_10rem_auto]"><select aria-label={`Chính sách cho ${enrollment.studentName}`} value={policyId} onChange={(event) => setPolicyId(event.target.value)}><option value="">Chọn chính sách</option>{policies.map((policy) => <option key={policy.id} value={policy.id}>{policy.name} · {feePolicyTypeDescription(policy)} · {formatVndAmount(policy.amount)}</option>)}</select><Input aria-label="Ngày áp dụng" type="date" min={enrollment.effectiveFrom} value={effectiveFrom} onChange={(event) => setEffectiveFrom(event.target.value)} /><Button variant="secondary" disabled={!policyId} onClick={() => void assign()}>Gán</Button></div>{message ? <p className="mt-2 text-sm font-semibold text-success">{message}</p> : null}{error ? <div className="mt-2"><ErrorNotice error={error} /></div> : null}</div>;
}

function EnrollmentsPanel({ tenantId, classId, items, policies, onChanged }: { tenantId: string; classId: string; items: Enrollment[]; policies: FeePolicy[]; onChanged: () => Promise<void> }) {
  const [query, setQuery] = useState(""); const [results, setResults] = useState<Student[]>([]); const [effectiveFrom, setEffectiveFrom] = useState(""); const [error, setError] = useState<unknown>();
  async function search(event: FormEvent) { event.preventDefault(); try { setResults((await listStudents(tenantId, { status: "ACTIVE", q: query, size: 20 })).items); } catch (reason) { setError(reason); } }
  async function enroll(studentId: string) { try { await createEnrollment(tenantId, classId, studentId, effectiveFrom || undefined); setResults([]); await onChanged(); } catch (reason) { setError(reason); } }
  async function end(enrollmentId: string) { const date = window.prompt("Ngày kết thúc (YYYY-MM-DD), để trống dùng hôm nay:", "") ?? undefined; if (date === undefined) return; try { await endEnrollment(tenantId, classId, enrollmentId, date || undefined); await onChanged(); } catch (reason) { setError(reason); } }
  return <Card className="p-4"><h2>Học viên đang ghi danh</h2>{error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}<div className="mt-4 space-y-3">{items.length === 0 ? <Alert>Chưa có học viên đang ghi danh.</Alert> : items.map((item) => <div key={item.id} className="rounded-control border border-line p-4"><div className="flex flex-wrap items-start justify-between gap-3"><div><Link className="font-semibold text-primary-strong hover:underline" href={`/manage/students/${item.studentId}`}>{item.studentName}</Link><p className="mt-1 text-sm text-muted">Từ {formatDate(item.effectiveFrom)}</p></div>{item.status === "ACTIVE" ? <Button variant="danger" onClick={() => void end(item.id)}>Kết thúc ghi danh</Button> : null}</div>{item.status === "ACTIVE" ? <EnrollmentFeeSelector tenantId={tenantId} classId={classId} enrollment={item} policies={policies} /> : null}</div>)}</div><form className="mt-5 rounded-control border border-dashed border-line-strong p-4" onSubmit={search}><h3 className="font-semibold">Ghi danh học viên</h3><div className="mt-3 grid gap-2 sm:grid-cols-[1fr_11rem_auto]"><Input aria-label="Tìm học viên để ghi danh" required placeholder="Nhập tên học viên" value={query} onChange={(event) => setQuery(event.target.value)} /><Input aria-label="Ngày bắt đầu ghi danh" type="date" value={effectiveFrom} onChange={(event) => setEffectiveFrom(event.target.value)} /><Button type="submit">Tìm</Button></div>{results.length ? <div className="mt-3 divide-y divide-line">{results.filter((student) => !items.some((item) => item.studentId === student.id && item.status === "ACTIVE")).map((student) => <div className="flex items-center justify-between gap-2 py-2" key={student.id}><span>{student.fullName}</span><Button variant="secondary" onClick={() => void enroll(student.id)}>Ghi danh</Button></div>)}</div> : null}</form></Card>;
}

function SessionsPanel({ tenantId, classId, items, onChanged }: { tenantId: string; classId: string; items: ClassSession[]; onChanged: () => Promise<void> }) {
  const [date, setDate] = useState(""); const [startTime, setStartTime] = useState(""); const [endTime, setEndTime] = useState(""); const [note, setNote] = useState(""); const [error, setError] = useState<unknown>();
  async function create(event: FormEvent) { event.preventDefault(); try { await createClassSession(tenantId, classId, { date, startTime, endTime, note: note.trim() || undefined }); setDate(""); setStartTime(""); setEndTime(""); setNote(""); await onChanged(); } catch (reason) { setError(reason); } }
  async function cancel(item: ClassSession) { const reason = window.prompt("Lý do hủy buổi học:", item.cancelReason ?? ""); if (reason === null) return; try { await cancelClassSession(tenantId, classId, item.id, reason); await onChanged(); } catch (cause) { setError(cause); } }
  return <Card className="p-4"><h2>Lịch buổi học</h2>{error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}<form className="mt-4 grid gap-2 sm:grid-cols-4" onSubmit={create}><Input aria-label="Ngày học" required type="date" value={date} onChange={(event) => setDate(event.target.value)} /><Input aria-label="Giờ bắt đầu" required type="time" value={startTime} onChange={(event) => setStartTime(event.target.value)} /><Input aria-label="Giờ kết thúc" required type="time" value={endTime} onChange={(event) => setEndTime(event.target.value)} /><Button type="submit">Tạo buổi</Button><Input className="sm:col-span-4" aria-label="Ghi chú buổi học" placeholder="Ghi chú (không bắt buộc)" value={note} onChange={(event) => setNote(event.target.value)} /></form><div className="mt-5 space-y-3">{items.length === 0 ? <Alert>Chưa có buổi học.</Alert> : items.map((item) => <div key={item.id} className="flex flex-wrap items-center justify-between gap-3 rounded-control border border-line p-4"><div><p className="font-semibold">{formatDate(item.date)} · {item.startTime}–{item.endTime}</p><p className="mt-1 text-sm text-muted">{item.status === "SCHEDULED" ? "Sắp diễn ra" : item.status === "COMPLETED" ? "Đã chốt" : `Đã hủy${item.cancelReason ? `: ${item.cancelReason}` : ""}`}</p></div><div className="flex gap-2">{item.status !== "CANCELLED" ? <Link className={buttonClass()} href={`/manage/classes/${classId}/sessions/${item.id}/attendance`}>Điểm danh</Link> : null}{item.status === "SCHEDULED" ? <Button variant="danger" onClick={() => void cancel(item)}>Hủy buổi</Button> : null}</div></div>)}</div></Card>;
}

export function ClassDetail({ classId }: { classId: string }) {
  const [tenantId, setTenantId] = useState(""); const [classroom, setClassroom] = useState<Classroom>(); const [teachers, setTeachers] = useState<TeacherAssignment[]>([]); const [enrollments, setEnrollments] = useState<Enrollment[]>([]); const [sessions, setSessions] = useState<ClassSession[]>([]); const [policies, setPolicies] = useState<FeePolicy[]>([]); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true);
  const load = useCallback(async (selectedTenantId?: string) => { const activeTenantId = selectedTenantId || tenantId; if (!activeTenantId) return; setError(undefined); try { const [classData, teacherData, enrollmentData, sessionData, policyData] = await Promise.all([getClassroom(activeTenantId, classId), listClassTeachers(activeTenantId, classId), listClassEnrollments(activeTenantId, classId), listClassSessions(activeTenantId, classId), listActiveFeePolicies(activeTenantId)]); setClassroom(classData); setTeachers(teacherData); setEnrollments(enrollmentData); setSessions(sessionData.items); setPolicies(policyData.items); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [classId, tenantId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" })); setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  async function activate() { if (!classroom) return; try { setClassroom(await changeClassroomStatus(tenantId, classId, "ACTIVE")); } catch (reason) { setError(reason); } }
  if (isLoading) return <Spinner label="Đang tải chi tiết lớp" />;
  if (!classroom || error) return error ? <ErrorNotice error={error} /> : null;
  return <div><PageHeader back={{ href: "/manage/classes", label: "Danh sách lớp" }} title={classroom.name} meta={classroom.subject || "Chưa ghi môn học"} actions={classroom.status === "DRAFT" ? <Button onClick={() => void activate()}>Kích hoạt lớp</Button> : <Badge tone={classroom.status === "ACTIVE" ? "success" : "neutral"}>{CLASSROOM_STATUS_LABELS[classroom.status]}</Badge>} /><div className="grid gap-3 lg:grid-cols-2"><TeachersPanel tenantId={tenantId} classId={classId} initial={teachers} onChanged={() => load()} /><SessionsPanel tenantId={tenantId} classId={classId} items={sessions} onChanged={() => load()} /></div><div className="mt-3"><EnrollmentsPanel tenantId={tenantId} classId={classId} items={enrollments} policies={policies} onChanged={() => load()} /></div></div>;
}
