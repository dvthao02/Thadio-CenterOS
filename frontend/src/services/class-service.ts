import { apiRequest } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type {
  AttendanceSheet,
  AttendanceStatus,
  CheckInResult,
  ClassCard,
  Classroom,
  ClassroomPage,
  ClassroomStatus,
  ClassSession,
  Enrollment,
  EnrollmentFeePolicy,
  FeePolicy,
  TeacherAssignment,
  TeacherSummary,
} from "@/types/management";

function tenantPath(tenantId: string, path: string): string {
  return `/api/v1/tenants/${encodeURIComponent(tenantId)}${path}`;
}

export function listClasses(tenantId: string, options: { status?: ClassroomStatus | ""; q?: string; page?: number; size?: number } = {}): Promise<ClassroomPage> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 20) });
  if (options.status) search.set("status", options.status);
  if (options.q) search.set("q", options.q);
  return apiRequest(tenantPath(tenantId, `/classes?${search}`));
}
export function listClassOverview(tenantId: string, options: { status?: ClassroomStatus | ""; q?: string; page?: number; size?: number } = {}): Promise<PageResponse<ClassCard>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 50) });
  if (options.status) search.set("status", options.status);
  if (options.q) search.set("q", options.q);
  return apiRequest(tenantPath(tenantId, `/classes/overview?${search}`));
}
export function getClassroom(tenantId: string, classId: string): Promise<Classroom> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}`));
}
export function createClassroom(tenantId: string, input: { name: string; subject?: string; startsOn?: string; endsOn?: string }): Promise<Classroom> {
  return apiRequest(tenantPath(tenantId, "/classes"), { method: "POST", body: input });
}
export function updateClassroom(tenantId: string, classId: string, input: { name: string; subject?: string; startsOn?: string; endsOn?: string; version: number }): Promise<Classroom> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}`), { method: "PATCH", body: input });
}
export function changeClassroomStatus(tenantId: string, classId: string, target: ClassroomStatus, effectiveTo?: string): Promise<Classroom> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/status`), { method: "POST", body: { target, effectiveTo } });
}
export function listClassTeachers(tenantId: string, classId: string): Promise<TeacherAssignment[]> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/teachers`));
}
export function listTeachers(tenantId: string): Promise<PageResponse<TeacherSummary>> {
  return apiRequest(tenantPath(tenantId, "/teachers?status=ACTIVE&page=0&size=100"));
}
export function assignTeacher(tenantId: string, classId: string, teacherId: string): Promise<TeacherAssignment> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/teachers/${encodeURIComponent(teacherId)}`), { method: "PUT" });
}
export function removeTeacher(tenantId: string, classId: string, teacherId: string): Promise<void> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/teachers/${encodeURIComponent(teacherId)}/remove`), { method: "POST" });
}
export function listClassEnrollments(tenantId: string, classId: string, status = ""): Promise<Enrollment[]> {
  const search = status ? `?status=${encodeURIComponent(status)}` : "";
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/enrollments${search}`));
}
export function createEnrollment(tenantId: string, classId: string, studentId: string, effectiveFrom?: string): Promise<Enrollment> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/enrollments`), { method: "POST", body: { studentId, effectiveFrom: effectiveFrom || undefined } });
}
export function endEnrollment(tenantId: string, classId: string, enrollmentId: string, effectiveTo?: string): Promise<Enrollment> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/enrollments/${encodeURIComponent(enrollmentId)}/end`), { method: "POST", body: effectiveTo ? { effectiveTo } : {} });
}
export function listClassSessions(tenantId: string, classId: string, options: { status?: string; from?: string; to?: string; page?: number; size?: number } = {}): Promise<PageResponse<ClassSession>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 50) });
  if (options.status) search.set("status", options.status);
  if (options.from) search.set("from", options.from);
  if (options.to) search.set("to", options.to);
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions?${search}`));
}
export function listSessions(tenantId: string, from: string, to: string, status?: ClassSession["status"]): Promise<PageResponse<ClassSession>> {
  const search = new URLSearchParams({ from, to, page: "0", size: "100" });
  if (status) search.set("status", status);
  return apiRequest(tenantPath(tenantId, `/sessions?${search}`));
}
export function listSessionCalendar(tenantId: string, options: { from: string; to: string; classId?: string; status?: ClassSession["status"] | ""; page?: number; size?: number }): Promise<PageResponse<ClassSession>> {
  const search = new URLSearchParams({
    from: options.from,
    to: options.to,
    page: String(options.page ?? 0),
    size: String(options.size ?? 50),
  });
  if (options.classId) search.set("classId", options.classId);
  if (options.status) search.set("status", options.status);
  return apiRequest(tenantPath(tenantId, `/sessions?${search}`));
}
export function createClassSession(tenantId: string, classId: string, input: { date: string; startTime: string; endTime: string; note?: string }): Promise<ClassSession> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions`), { method: "POST", body: input });
}
export function generateClassSessions(tenantId: string, classId: string, input: { fromDate: string; toDate: string; weekdays: string[]; startTime: string; endTime: string }): Promise<{ created: number; skipped: number }> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions/generate`), { method: "POST", body: input });
}
export function updateClassSession(tenantId: string, classId: string, sessionId: string, input: { date: string; startTime: string; endTime: string; note?: string; version: number }): Promise<ClassSession> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions/${encodeURIComponent(sessionId)}`), { method: "PATCH", body: input });
}
export function cancelClassSession(tenantId: string, classId: string, sessionId: string, reason: string): Promise<ClassSession> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions/${encodeURIComponent(sessionId)}/cancel`), { method: "POST", body: { reason: reason || undefined } });
}
export function getAttendance(tenantId: string, classId: string, sessionId: string): Promise<AttendanceSheet> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions/${encodeURIComponent(sessionId)}/attendance`));
}
export function saveAttendance(tenantId: string, classId: string, sessionId: string, marks: Array<{ enrollmentId: string; status: AttendanceStatus; note?: string }>): Promise<AttendanceSheet> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions/${encodeURIComponent(sessionId)}/attendance`), { method: "PUT", body: { marks } });
}
export function completeAttendance(tenantId: string, classId: string, sessionId: string): Promise<AttendanceSheet> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions/${encodeURIComponent(sessionId)}/complete`), { method: "POST" });
}
export function adjustAttendance(tenantId: string, classId: string, sessionId: string, reason: string, marks: Array<{ enrollmentId: string; status: AttendanceStatus; note?: string }>): Promise<AttendanceSheet> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions/${encodeURIComponent(sessionId)}/attendance/adjust`), { method: "POST", body: { reason, marks } });
}
export function checkIn(tenantId: string, classId: string, sessionId: string, code: string, status: "PRESENT" | "LATE"): Promise<CheckInResult> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/sessions/${encodeURIComponent(sessionId)}/check-in`), { method: "POST", body: { code, status } });
}
export function listEnrollmentFeePolicies(tenantId: string, classId: string, enrollmentId: string): Promise<EnrollmentFeePolicy[]> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/enrollments/${encodeURIComponent(enrollmentId)}/fee-policies`));
}
export function assignEnrollmentFeePolicy(tenantId: string, classId: string, enrollmentId: string, feePolicyId: string, effectiveFrom?: string): Promise<EnrollmentFeePolicy> {
  return apiRequest(tenantPath(tenantId, `/classes/${encodeURIComponent(classId)}/enrollments/${encodeURIComponent(enrollmentId)}/fee-policies`), { method: "POST", body: { feePolicyId, effectiveFrom: effectiveFrom || undefined } });
}
export function listActiveFeePolicies(tenantId: string): Promise<PageResponse<FeePolicy>> {
  return apiRequest(tenantPath(tenantId, "/fee-policies?status=ACTIVE&page=0&size=100"));
}
