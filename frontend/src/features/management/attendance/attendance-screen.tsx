"use client";

import { type FormEvent, useCallback, useEffect, useMemo, useRef, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatDate, formatTimeRange } from "@/lib/utils";
import { adjustAttendance, checkIn, completeAttendance, getAttendance, saveAttendance } from "@/services/class-service";
import type { AttendanceItem, AttendanceSheet, AttendanceStatus, CheckInResult } from "@/types/management";

import { createBarcodeDetector, createScanDeduplicator } from "./qr-scanner";

const STATUS_OPTIONS: Array<{ value: AttendanceStatus; label: string; short: string; className: string }> = [
  { value: "PRESENT", label: "Có mặt", short: "Có mặt", className: "border-success-line bg-success-soft text-success" },
  { value: "LATE", label: "Đi muộn", short: "Muộn", className: "border-warning-line bg-warning-soft text-warning" },
  { value: "ABSENT_EXCUSED", label: "Vắng có phép", short: "Vắng phép", className: "border-info-line bg-info-soft text-info" },
  { value: "ABSENT_UNEXCUSED", label: "Vắng không phép", short: "Vắng", className: "border-danger-line bg-danger-soft text-danger" },
];

function Scanner({ tenantId, classId, sessionId, onCheckedIn }: { tenantId: string; classId: string; sessionId: string; onCheckedIn: (result: CheckInResult) => void }) {
  const videoRef = useRef<HTMLVideoElement>(null); const detector = useMemo(() => createBarcodeDetector(), []); const acceptRef = useRef(createScanDeduplicator());
  const [code, setCode] = useState(""); const [status, setStatus] = useState<"PRESENT" | "LATE">("PRESENT"); const [isCameraOn, setIsCameraOn] = useState(false); const [isSubmitting, setIsSubmitting] = useState(false); const [result, setResult] = useState<CheckInResult>(); const [error, setError] = useState<unknown>();
  const canUseCamera = Boolean(detector && typeof navigator !== "undefined" && navigator.mediaDevices?.getUserMedia);
  const onCheckedInRef = useRef(onCheckedIn);
  useEffect(() => { onCheckedInRef.current = onCheckedIn; }, [onCheckedIn]);

  const submitCode = useCallback(async (value: string) => {
    const normalized = value.trim(); if (!normalized || !acceptRef.current(normalized)) return;
    setIsSubmitting(true); setError(undefined);
    try { const next = await checkIn(tenantId, classId, sessionId, normalized, status); setResult(next); onCheckedInRef.current(next); setCode(""); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }, [classId, sessionId, status, tenantId]);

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
  return <Card className="p-4"><div className="flex flex-wrap items-center justify-between gap-3"><div><h2>Quét thẻ học viên</h2><p className="text-sm text-muted">Mã quét lại không ghi đè trạng thái đã có.</p></div>{canUseCamera ? <Button variant="secondary" size="sm" icon={isCameraOn ? "ban" : "eye"} onClick={() => setIsCameraOn((value) => !value)}>{isCameraOn ? "Tắt camera" : "Bật camera"}</Button> : null}</div>
    {isCameraOn ? <video ref={videoRef} className="mt-4 aspect-video w-full rounded-control bg-slate-950 object-cover" muted playsInline aria-label="Camera quét mã QR" /> : null}
    {!canUseCamera ? <Alert className="mt-3">Trình duyệt không hỗ trợ quét QR bằng camera. Bạn vẫn có thể nhập mã thủ công.</Alert> : null}
    <form className="mt-4 grid gap-2 sm:grid-cols-[1fr_8rem_auto]" onSubmit={manual}><Input aria-label="Mã thẻ điểm danh" placeholder="Mã hoặc classos:checkin:…" value={code} onChange={(event) => setCode(event.target.value)} /><select aria-label="Trạng thái quét" value={status} onChange={(event) => setStatus(event.target.value as "PRESENT" | "LATE")}><option value="PRESENT">Có mặt</option><option value="LATE">Đi muộn</option></select><Button type="submit" icon="done" disabled={!code.trim() || isSubmitting}>{isSubmitting ? "Đang ghi…" : "Ghi nhận"}</Button></form>
    {result ? <Alert className="mt-3" tone="success"><strong>{result.studentName}</strong>: {result.alreadyMarked ? "đã điểm danh trước đó" : result.status === "PRESENT" ? "Có mặt" : "Đi muộn"}. Tiến độ {result.markedCount}/{result.totalStudents}.</Alert> : null}{error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
  </Card>;
}

function AttendanceRow({ item, disabled, onChange }: { item: AttendanceItem; disabled: boolean; onChange: (next: AttendanceItem) => void }) {
  return <Card className="p-4"><div className="flex items-start justify-between gap-3"><div><h3>{item.studentName}</h3><p className="mt-1 text-xs text-muted">{item.status ? "Đã chọn trạng thái" : "Chưa điểm danh"}</p></div>{item.status ? <span className="rounded-full bg-hover px-2 py-1 text-xs font-semibold">{STATUS_OPTIONS.find((option) => option.value === item.status)?.label}</span> : null}</div><div className="mt-4 grid grid-cols-2 gap-2">{STATUS_OPTIONS.map((option) => <button key={option.value} type="button" disabled={disabled} aria-pressed={item.status === option.value} className={`min-h-14 rounded-control border-2 px-2 py-2 text-sm font-semibold ${option.className} ${item.status === option.value ? "ring-2 ring-primary ring-offset-2" : "opacity-75"}`} onClick={() => onChange({ ...item, status: option.value })}>{option.short}</button>)}</div><label className="mt-4 block text-sm font-semibold" htmlFor={`note-${item.enrollmentId}`}>Ghi chú</label><Input id={`note-${item.enrollmentId}`} className="mt-1" disabled={disabled} value={item.note ?? ""} onChange={(event) => onChange({ ...item, note: event.target.value })} /></Card>;
}

export function AttendanceScreen({ classId, sessionId }: { classId: string; sessionId: string }) {
  const { membership } = useSelectedMembership(); const canAdjust = membership?.permissions.includes("attendance.adjust") ?? false;
  const [tenantId, setTenantId] = useState(""); const [sheet, setSheet] = useState<AttendanceSheet>(); const [items, setItems] = useState<AttendanceItem[]>([]); const [adjustReason, setAdjustReason] = useState(""); const [error, setError] = useState<unknown>(); const [message, setMessage] = useState(""); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false);
  const [isConfirming, setIsConfirming] = useState(false);
  const load = useCallback(async (selected?: string) => { const active = selected || getSelectedTenantId(); if (!active) return; setError(undefined); try { const next = await getAttendance(active, classId, sessionId); setSheet(next); setItems(next.items); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [classId, sessionId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" })); setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  const markedCount = useMemo(() => items.filter((item) => item.status).length, [items]); const isCompleted = sheet?.sessionStatus === "COMPLETED";
  const marks = () => items.filter((item): item is AttendanceItem & { status: AttendanceStatus } => Boolean(item.status)).map((item) => ({ enrollmentId: item.enrollmentId, status: item.status, note: item.note?.trim() || undefined }));
  async function save() { setIsSubmitting(true); setError(undefined); setMessage(""); try { const next = isCompleted ? await adjustAttendance(tenantId, classId, sessionId, adjustReason.trim(), marks()) : await saveAttendance(tenantId, classId, sessionId, marks()); setSheet(next); setItems(next.items); setMessage(isCompleted ? "Đã lưu điều chỉnh sau chốt." : "Đã lưu điểm danh."); } catch (reason) { setError(reason); } finally { setIsSubmitting(false); } }
  async function complete() {
    setIsConfirming(false);
    setIsSubmitting(true); setError(undefined); setMessage("");
    try {
      // Máy chủ chốt theo dữ liệu ĐÃ LƯU, nên phải lưu những gì đang hiển thị trước; lưu lỗi thì không chốt.
      if (isDirty) { const saved = await saveAttendance(tenantId, classId, sessionId, marks()); setSheet(saved); setItems(saved.items); }
      const next = await completeAttendance(tenantId, classId, sessionId); setSheet(next); setItems(next.items); setMessage("Đã chốt buổi học.");
    } catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }
  /** Chỉ cập nhật học viên vừa quét; không tải lại cả bảng vì sẽ mất lựa chọn chưa lưu của người khác. */
  function applyCheckIn(result: CheckInResult) {
    if (!items.some((item) => item.enrollmentId === result.enrollmentId)) { if (!isDirty) void load(); return; }
    const withResult = (item: AttendanceItem) => item.enrollmentId === result.enrollmentId ? { ...item, status: result.status } : item;
    setSheet((current) => current ? { ...current, items: current.items.map(withResult) } : current);
    // Quét lại học viên đã có điểm danh không đổi gì trên máy chủ, nên giữ lựa chọn đang sửa.
    setItems((current) => current.map((item) => result.alreadyMarked && item.status ? item : withResult(item)));
  }
  const isDirty = items.some((item) => { const saved = sheet?.items.find((value) => value.enrollmentId === item.enrollmentId); return saved?.status !== item.status || (saved?.note ?? "") !== (item.note ?? ""); });
  useEffect(() => {
    if (!isDirty) return;
    const warn = (event: BeforeUnloadEvent) => { event.preventDefault(); };
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [isDirty]);
  if (isLoading) return <Spinner label="Đang tải bảng điểm danh" />; if (!sheet || !tenantId) return error ? <ErrorNotice error={error} /> : null;
  return <div className="pb-20"><PageHeader back={{ href: `/manage/classes/${classId}`, label: "Chi tiết lớp" }} title="Điểm danh buổi học" meta={`${formatDate(sheet.date)} · ${formatTimeRange(sheet.startTime, sheet.endTime)}`} actions={<span className="ui-badge ui-badge--info">Tiến độ {markedCount}/{sheet.totalStudents}</span>} /><div className="mx-auto max-w-3xl">
    {!isCompleted ? <div className="mt-5"><Scanner tenantId={tenantId} classId={classId} sessionId={sessionId} onCheckedIn={applyCheckIn} /></div> : null}
    {isCompleted && !canAdjust ? <Alert className="mt-5">Buổi đã chốt. Tài khoản của bạn không có quyền điều chỉnh sau chốt.</Alert> : null}{isCompleted && canAdjust ? <Card className="mt-3 p-4"><label className="font-semibold" htmlFor="adjust-reason">Lý do điều chỉnh sau chốt</label><Input id="adjust-reason" className="mt-2" required value={adjustReason} onChange={(event) => setAdjustReason(event.target.value)} placeholder="Bắt buộc nhập lý do" /></Card> : null}
    <div className="mt-5 grid gap-4">{items.length === 0 ? <Alert>Buổi học không có học viên trong danh sách điểm danh.</Alert> : items.map((item) => <AttendanceRow key={item.enrollmentId} item={item} disabled={Boolean(isCompleted && !canAdjust)} onChange={(next) => setItems((current) => current.map((value) => value.enrollmentId === next.enrollmentId ? next : value))} />)}</div>
    {isDirty ? <p className="mt-4 text-sm font-semibold text-warning" role="status">Có thay đổi chưa lưu.</p> : null}{error ? <div className="mt-4"><ErrorNotice error={error} /></div> : null}{message ? <div className="mt-4"><Alert tone="success">{message}</Alert></div> : null}
    </div><div className="ui-actionbar"><div className="mx-auto flex max-w-3xl gap-2">{!isCompleted ? <><Button className="flex-1" variant="secondary" icon="save" disabled={isSubmitting || markedCount === 0} onClick={() => void save()}>{isSubmitting ? "Đang lưu…" : "Lưu tạm"}</Button><Button className="flex-1" icon="done" disabled={isSubmitting || markedCount !== sheet.totalStudents} title={markedCount !== sheet.totalStudents ? `Còn ${sheet.totalStudents - markedCount} học viên chưa điểm danh` : undefined} onClick={() => setIsConfirming(true)}>Chốt buổi{markedCount !== sheet.totalStudents ? ` (còn ${sheet.totalStudents - markedCount})` : ""}</Button></> : canAdjust ? <Button className="w-full" icon="save" disabled={isSubmitting || !adjustReason.trim()} onClick={() => void save()}>{isSubmitting ? "Đang lưu…" : "Lưu điều chỉnh"}</Button> : null}</div></div>
    {isConfirming ? <ConfirmDialog title="Chốt buổi học" confirmLabel="Xác nhận chốt" onCancel={() => setIsConfirming(false)} onConfirm={complete}>Sau khi chốt chỉ người có quyền điều chỉnh mới sửa được.</ConfirmDialog> : null}
  </div>;
}
