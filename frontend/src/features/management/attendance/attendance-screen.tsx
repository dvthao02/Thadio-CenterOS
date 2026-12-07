"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useMemo, useRef, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { adjustAttendance, checkIn, completeAttendance, getAttendance, saveAttendance } from "@/services/class-service";
import type { AttendanceItem, AttendanceSheet, AttendanceStatus, CheckInResult } from "@/types/management";

import { createBarcodeDetector, createScanDeduplicator } from "./qr-scanner";

const STATUS_OPTIONS: Array<{ value: AttendanceStatus; label: string; short: string; className: string }> = [
  { value: "PRESENT", label: "Có mặt", short: "Có mặt", className: "border-emerald-300 bg-emerald-50 text-emerald-900" },
  { value: "LATE", label: "Đi muộn", short: "Muộn", className: "border-amber-300 bg-amber-50 text-amber-900" },
  { value: "ABSENT_EXCUSED", label: "Vắng có phép", short: "Vắng phép", className: "border-blue-300 bg-blue-50 text-blue-900" },
  { value: "ABSENT_UNEXCUSED", label: "Vắng không phép", short: "Vắng", className: "border-red-300 bg-red-50 text-red-900" },
];

function Scanner({ tenantId, classId, sessionId, onCheckedIn }: { tenantId: string; classId: string; sessionId: string; onCheckedIn: (result: CheckInResult) => void }) {
  const videoRef = useRef<HTMLVideoElement>(null); const detector = useMemo(() => createBarcodeDetector(), []); const acceptRef = useRef(createScanDeduplicator());
  const [code, setCode] = useState(""); const [status, setStatus] = useState<"PRESENT" | "LATE">("PRESENT"); const [isCameraOn, setIsCameraOn] = useState(false); const [isSubmitting, setIsSubmitting] = useState(false); const [result, setResult] = useState<CheckInResult>(); const [error, setError] = useState<unknown>();
  const canUseCamera = Boolean(detector && typeof navigator !== "undefined" && navigator.mediaDevices?.getUserMedia);

  const submitCode = useCallback(async (value: string) => {
    const normalized = value.trim(); if (!normalized || !acceptRef.current(normalized)) return;
    setIsSubmitting(true); setError(undefined);
    try { const next = await checkIn(tenantId, classId, sessionId, normalized, status); setResult(next); onCheckedIn(next); setCode(""); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }, [classId, onCheckedIn, sessionId, status, tenantId]);

  useEffect(() => {
    if (!isCameraOn || !videoRef.current || !detector) return;
    let stream: MediaStream | undefined; let stopped = false; let timer: ReturnType<typeof setInterval> | undefined;
    navigator.mediaDevices.getUserMedia({ video: { facingMode: { ideal: "environment" } }, audio: false }).then(async (mediaStream) => {
      stream = mediaStream; if (stopped || !videoRef.current) return; videoRef.current.srcObject = mediaStream; await videoRef.current.play();
      timer = setInterval(() => { const video = videoRef.current; if (!video || video.readyState < 2 || isSubmitting) return; detector.detect(video).then((values) => { const rawValue = values[0]?.rawValue; if (rawValue) void submitCode(rawValue); }).catch(() => undefined); }, 700);
    }).catch((reason: unknown) => { setError(reason); setIsCameraOn(false); });
    return () => { stopped = true; if (timer) clearInterval(timer); stream?.getTracks().forEach((track) => track.stop()); };
  }, [detector, isCameraOn, isSubmitting, submitCode]);

  function manual(event: FormEvent) { event.preventDefault(); void submitCode(code); }
  return <Card className="p-4"><div className="flex flex-wrap items-center justify-between gap-3"><div><h2 className="text-lg font-black">Quét thẻ học viên</h2><p className="text-sm text-slate-600">Mã quét lại không ghi đè trạng thái đã có.</p></div>{canUseCamera ? <Button variant="secondary" onClick={() => setIsCameraOn((value) => !value)}>{isCameraOn ? "Tắt camera" : "Bật camera"}</Button> : null}</div>
    {isCameraOn ? <video ref={videoRef} className="mt-4 aspect-video w-full rounded-xl bg-slate-950 object-cover" muted playsInline aria-label="Camera quét mã QR" /> : null}
    {!canUseCamera ? <Alert className="mt-3">Trình duyệt không hỗ trợ quét QR bằng camera. Bạn vẫn có thể nhập mã thủ công.</Alert> : null}
    <form className="mt-4 grid gap-2 sm:grid-cols-[1fr_8rem_auto]" onSubmit={manual}><Input aria-label="Mã thẻ điểm danh" placeholder="Mã hoặc classos:checkin:…" value={code} onChange={(event) => setCode(event.target.value)} /><select aria-label="Trạng thái quét" className="min-h-11 rounded-xl border border-slate-300 bg-white px-3" value={status} onChange={(event) => setStatus(event.target.value as "PRESENT" | "LATE")}><option value="PRESENT">Có mặt</option><option value="LATE">Đi muộn</option></select><Button type="submit" disabled={!code.trim() || isSubmitting}>{isSubmitting ? "Đang ghi…" : "Ghi nhận"}</Button></form>
    {result ? <Alert className="mt-3" tone="success"><strong>{result.studentName}</strong>: {result.alreadyMarked ? "đã điểm danh trước đó" : result.status === "PRESENT" ? "Có mặt" : "Đi muộn"}. Tiến độ {result.markedCount}/{result.totalStudents}.</Alert> : null}{error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
  </Card>;
}

function AttendanceRow({ item, disabled, onChange }: { item: AttendanceItem; disabled: boolean; onChange: (next: AttendanceItem) => void }) {
  return <Card className="p-4"><div className="flex items-start justify-between gap-3"><div><h3 className="text-lg font-black">{item.studentName}</h3><p className="mt-1 text-xs text-slate-500">{item.status ? "Đã chọn trạng thái" : "Chưa điểm danh"}</p></div>{item.status ? <span className="rounded-full bg-slate-100 px-2 py-1 text-xs font-bold">{STATUS_OPTIONS.find((option) => option.value === item.status)?.label}</span> : null}</div><div className="mt-4 grid grid-cols-2 gap-2">{STATUS_OPTIONS.map((option) => <button key={option.value} type="button" disabled={disabled} aria-pressed={item.status === option.value} className={`min-h-14 rounded-xl border-2 px-2 py-2 text-sm font-bold ${option.className} ${item.status === option.value ? "ring-2 ring-cyan-700 ring-offset-2" : "opacity-75"}`} onClick={() => onChange({ ...item, status: option.value })}>{option.short}</button>)}</div><label className="mt-4 block text-sm font-semibold" htmlFor={`note-${item.enrollmentId}`}>Ghi chú</label><Input id={`note-${item.enrollmentId}`} className="mt-1" disabled={disabled} value={item.note ?? ""} onChange={(event) => onChange({ ...item, note: event.target.value })} /></Card>;
}

export function AttendanceScreen({ classId, sessionId }: { classId: string; sessionId: string }) {
  const { membership } = useSelectedMembership(); const canAdjust = membership?.permissions.includes("attendance.adjust") ?? false;
  const [tenantId, setTenantId] = useState(""); const [sheet, setSheet] = useState<AttendanceSheet>(); const [items, setItems] = useState<AttendanceItem[]>([]); const [adjustReason, setAdjustReason] = useState(""); const [error, setError] = useState<unknown>(); const [message, setMessage] = useState(""); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false);
  const load = useCallback(async (selected?: string) => { const active = selected || tenantId; if (!active) return; setError(undefined); try { const next = await getAttendance(active, classId, sessionId); setSheet(next); setItems(next.items); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [classId, sessionId, tenantId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" })); setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  const markedCount = useMemo(() => items.filter((item) => item.status).length, [items]); const isCompleted = sheet?.sessionStatus === "COMPLETED";
  const marks = () => items.filter((item): item is AttendanceItem & { status: AttendanceStatus } => Boolean(item.status)).map((item) => ({ enrollmentId: item.enrollmentId, status: item.status, note: item.note?.trim() || undefined }));
  async function save() { setIsSubmitting(true); setError(undefined); setMessage(""); try { const next = isCompleted ? await adjustAttendance(tenantId, classId, sessionId, adjustReason.trim(), marks()) : await saveAttendance(tenantId, classId, sessionId, marks()); setSheet(next); setItems(next.items); setMessage(isCompleted ? "Đã lưu điều chỉnh sau chốt." : "Đã lưu điểm danh."); } catch (reason) { setError(reason); } finally { setIsSubmitting(false); } }
  async function complete() { if (!window.confirm("Chốt buổi học? Sau khi chốt chỉ người có quyền điều chỉnh mới sửa được.")) return; setIsSubmitting(true); setError(undefined); try { const next = await completeAttendance(tenantId, classId, sessionId); setSheet(next); setItems(next.items); setMessage("Đã chốt buổi học."); } catch (reason) { setError(reason); } finally { setIsSubmitting(false); } }
  if (isLoading) return <Spinner label="Đang tải bảng điểm danh" />; if (!sheet || !tenantId) return error ? <ErrorNotice error={error} /> : null;
  return <div className="mx-auto max-w-3xl pb-28"><Link className="text-sm font-bold text-cyan-800 hover:underline" href={`/manage/classes/${classId}`}>← Chi tiết lớp</Link><div className="mt-4 flex flex-wrap items-end justify-between gap-3"><div><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Điểm danh buổi học</p><h1 className="mt-1 text-3xl font-black">{sheet.date} · {sheet.startTime}–{sheet.endTime}</h1></div><div className="rounded-xl bg-cyan-900 px-4 py-3 text-white"><p className="text-xs uppercase tracking-wide">Tiến độ</p><p className="text-2xl font-black">{markedCount}/{sheet.totalStudents}</p></div></div>
    {!isCompleted ? <div className="mt-5"><Scanner tenantId={tenantId} classId={classId} sessionId={sessionId} onCheckedIn={() => void load()} /></div> : null}
    {isCompleted && !canAdjust ? <Alert className="mt-5">Buổi đã chốt. Tài khoản của bạn không có quyền điều chỉnh sau chốt.</Alert> : null}{isCompleted && canAdjust ? <Card className="mt-5 p-4"><label className="font-bold" htmlFor="adjust-reason">Lý do điều chỉnh sau chốt</label><Input id="adjust-reason" className="mt-2" required value={adjustReason} onChange={(event) => setAdjustReason(event.target.value)} placeholder="Bắt buộc nhập lý do" /></Card> : null}
    <div className="mt-5 grid gap-4">{items.length === 0 ? <Alert>Buổi học không có học viên trong danh sách điểm danh.</Alert> : items.map((item) => <AttendanceRow key={item.enrollmentId} item={item} disabled={Boolean(isCompleted && !canAdjust)} onChange={(next) => setItems((current) => current.map((value) => value.enrollmentId === next.enrollmentId ? next : value))} />)}</div>
    {error ? <div className="mt-4"><ErrorNotice error={error} />{error instanceof ApiError && error.status === 409 ? <p className="mt-2 text-sm text-red-800">Chưa thể chốt hoặc cập nhật buổi này. Hãy kiểm tra học viên chưa điểm danh, trạng thái buổi hoặc dữ liệu vừa thay đổi.</p> : null}</div> : null}{message ? <div className="mt-4"><Alert tone="success">{message}</Alert></div> : null}
    <div className="fixed inset-x-0 bottom-0 z-20 border-t border-slate-200 bg-white/95 p-3 backdrop-blur md:left-[17rem]"><div className="mx-auto flex max-w-3xl gap-2">{!isCompleted ? <><Button className="flex-1" variant="secondary" disabled={isSubmitting || markedCount === 0} onClick={() => void save()}>{isSubmitting ? "Đang lưu…" : "Lưu tạm"}</Button><Button className="flex-1" disabled={isSubmitting || markedCount !== sheet.totalStudents} title={markedCount !== sheet.totalStudents ? `Còn ${sheet.totalStudents - markedCount} học viên chưa điểm danh` : undefined} onClick={() => void complete()}>Chốt buổi{markedCount !== sheet.totalStudents ? ` (còn ${sheet.totalStudents - markedCount})` : ""}</Button></> : canAdjust ? <Button className="w-full" disabled={isSubmitting || !adjustReason.trim()} onClick={() => void save()}>{isSubmitting ? "Đang lưu…" : "Lưu điều chỉnh"}</Button> : null}</div></div>
  </div>;
}
