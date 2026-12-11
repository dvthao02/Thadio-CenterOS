"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useMemo, useRef, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { Button, buttonClass, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Pager } from "@/components/ui/pager";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { formatDate, formatTimeRange, toLocalDateInput } from "@/lib/utils";
import {
  cancelClassSession,
  createClassSession,
  generateClassSessions,
  listClasses,
  listSessionCalendar,
  updateClassSession,
} from "@/services/class-service";
import type { Classroom, ClassSession, ClassSessionStatus } from "@/types/management";

const PAGE_SIZE = 50;
const SESSION_LABELS: Record<ClassSessionStatus, string> = {
  SCHEDULED: "Chờ điểm danh",
  COMPLETED: "Đã chốt",
  CANCELLED: "Đã hủy",
};
const SESSION_TONES: Record<ClassSessionStatus, BadgeTone> = {
  SCHEDULED: "warning",
  COMPLETED: "success",
  CANCELLED: "neutral",
};
const WEEKDAYS = [
  { value: "MONDAY", label: "T2" },
  { value: "TUESDAY", label: "T3" },
  { value: "WEDNESDAY", label: "T4" },
  { value: "THURSDAY", label: "T5" },
  { value: "FRIDAY", label: "T6" },
  { value: "SATURDAY", label: "T7" },
  { value: "SUNDAY", label: "CN" },
] as const;

interface SessionFormValue {
  classId: string;
  date: string;
  startTime: string;
  endTime: string;
  note: string;
}

interface GenerateFormValue {
  classId: string;
  fromDate: string;
  toDate: string;
  weekdays: string[];
  startTime: string;
  endTime: string;
}

function parseLocalDate(value: string): Date {
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day, 12);
}

function addDays(value: string, days: number): string {
  const date = parseLocalDate(value);
  date.setDate(date.getDate() + days);
  return toLocalDateInput(date);
}

function startOfWeek(value: string): string {
  const date = parseLocalDate(value);
  const offset = (date.getDay() + 6) % 7;
  date.setDate(date.getDate() - offset);
  return toLocalDateInput(date);
}

function weekdayLabel(value: string): string {
  const label = new Intl.DateTimeFormat("vi-VN", { weekday: "long" }).format(parseLocalDate(value));
  return `${label.charAt(0).toUpperCase()}${label.slice(1)}`;
}

async function listAllActiveClasses(tenantId: string): Promise<Classroom[]> {
  const first = await listClasses(tenantId, { status: "ACTIVE", page: 0, size: 100 });
  const items = [...first.items];
  for (let page = 1; items.length < first.totalItems; page += 1) {
    const next = await listClasses(tenantId, { status: "ACTIVE", page, size: 100 });
    items.push(...next.items);
    if (next.items.length === 0) break;
  }
  return items;
}

function SessionFields({ value, classes, onChange, includeClass = true, disabled = false }: {
  value: SessionFormValue;
  classes: Classroom[];
  onChange: (next: SessionFormValue) => void;
  includeClass?: boolean;
  disabled?: boolean;
}) {
  return (
    <div className="grid gap-4">
      {includeClass ? (
        <div>
          <label className="mb-1 block font-semibold" htmlFor="session-class">Lớp</label>
          <select id="session-class" className="w-full" required disabled={disabled} value={value.classId} onChange={(event) => onChange({ ...value, classId: event.target.value })}>
            <option value="">Chọn lớp</option>
            {classes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
          </select>
        </div>
      ) : null}
      <div className="grid gap-4 sm:grid-cols-3">
        <div><label className="mb-1 block font-semibold" htmlFor="session-date">Ngày học</label><Input id="session-date" type="date" required disabled={disabled} value={value.date} onChange={(event) => onChange({ ...value, date: event.target.value })} /></div>
        <div><label className="mb-1 block font-semibold" htmlFor="session-start">Bắt đầu</label><Input id="session-start" type="time" required disabled={disabled} value={value.startTime} onChange={(event) => onChange({ ...value, startTime: event.target.value })} /></div>
        <div><label className="mb-1 block font-semibold" htmlFor="session-end">Kết thúc</label><Input id="session-end" type="time" required disabled={disabled} value={value.endTime} onChange={(event) => onChange({ ...value, endTime: event.target.value })} /></div>
      </div>
      <div><label className="mb-1 block font-semibold" htmlFor="session-note">Ghi chú</label><textarea id="session-note" className="w-full" maxLength={500} disabled={disabled} value={value.note} onChange={(event) => onChange({ ...value, note: event.target.value })} /></div>
    </div>
  );
}

export function ScheduleScreen() {
  const { membership, isLoading: isMembershipLoading } = useSelectedMembership();
  const toast = useToast();
  const [anchor, setAnchor] = useState(() => toLocalDateInput(new Date()));
  const [classId, setClassId] = useState("");
  const [status, setStatus] = useState<ClassSessionStatus | "">("");
  const [page, setPage] = useState(0);
  const [classes, setClasses] = useState<Classroom[]>([]);
  const [sessions, setSessions] = useState<ClassSession[]>([]);
  const [total, setTotal] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState<unknown>();
  const [formError, setFormError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [editing, setEditing] = useState<ClassSession | "new">();
  const [sessionForm, setSessionForm] = useState<SessionFormValue>({ classId: "", date: anchor, startTime: "08:00", endTime: "09:30", note: "" });
  const [isGenerating, setIsGenerating] = useState(false);
  const [generateForm, setGenerateForm] = useState<GenerateFormValue>({ classId: "", fromDate: anchor, toDate: anchor, weekdays: ["MONDAY", "WEDNESDAY", "FRIDAY"], startTime: "18:00", endTime: "19:30" });
  const [cancelling, setCancelling] = useState<ClassSession>();
  const [cancelReason, setCancelReason] = useState("");
  const reloadRequest = useRef(0);

  const weekStart = useMemo(() => startOfWeek(anchor), [anchor]);
  const weekEnd = useMemo(() => addDays(weekStart, 6), [weekStart]);
  const canManage = membership?.permissions.includes("schedule.manage") ?? false;
  const canReadAttendance = membership?.permissions.includes("attendance.read") ?? false;
  const canWriteAttendance = membership?.permissions.includes("attendance.write") ?? false;

  const reload = useCallback(async () => {
    const request = ++reloadRequest.current;
    if (!membership) {
      setIsLoading(false);
      return;
    }
    setIsLoading(true);
    setLoadError(undefined);
    try {
      const result = await listSessionCalendar(membership.tenantId, { from: weekStart, to: weekEnd, classId, status, page, size: PAGE_SIZE });
      if (request !== reloadRequest.current) return;
      setSessions(result.items);
      setTotal(result.totalItems);
    } catch (error) {
      if (request === reloadRequest.current) setLoadError(error);
    } finally {
      if (request === reloadRequest.current) setIsLoading(false);
    }
  }, [classId, membership, page, status, weekEnd, weekStart]);

  useEffect(() => {
    const timer = setTimeout(() => { void reload(); }, 0);
    return () => clearTimeout(timer);
  }, [reload]);

  useEffect(() => {
    if (!membership) return;
    let current = true;
    listAllActiveClasses(membership.tenantId)
      .then((items) => { if (current) setClasses(items); })
      .catch((error: unknown) => { if (current) setLoadError(error); });
    return () => { current = false; };
  }, [membership]);

  function changeWeek(next: string) {
    setPage(0);
    setAnchor(next);
  }

  function openCreate() {
    setFormError(undefined);
    setSessionForm({ classId: classId || classes[0]?.id || "", date: anchor, startTime: "08:00", endTime: "09:30", note: "" });
    setEditing("new");
  }

  function openEdit(item: ClassSession) {
    setFormError(undefined);
    setSessionForm({ classId: item.classId, date: item.date, startTime: item.startTime.slice(0, 5), endTime: item.endTime.slice(0, 5), note: item.note ?? "" });
    setEditing(item);
  }

  async function submitSession(event: FormEvent) {
    event.preventDefault();
    if (!membership || !editing) return;
    if (sessionForm.endTime <= sessionForm.startTime) {
      setFormError(new Error("Giờ kết thúc phải sau giờ bắt đầu."));
      return;
    }
    setIsSubmitting(true);
    setFormError(undefined);
    try {
      const input = { date: sessionForm.date, startTime: sessionForm.startTime, endTime: sessionForm.endTime, note: sessionForm.note.trim() || undefined };
      if (editing === "new") {
        await createClassSession(membership.tenantId, sessionForm.classId, input);
        toast("Đã tạo buổi học.");
      } else {
        await updateClassSession(membership.tenantId, editing.classId, editing.id, { ...input, version: editing.version });
        toast("Đã cập nhật buổi học.");
      }
      setEditing(undefined);
      await reload();
    } catch (error) {
      setFormError(error);
    } finally {
      setIsSubmitting(false);
    }
  }

  function openGenerate() {
    setFormError(undefined);
    setGenerateForm({ classId: classId || classes[0]?.id || "", fromDate: weekStart, toDate: weekEnd, weekdays: ["MONDAY", "WEDNESDAY", "FRIDAY"], startTime: "18:00", endTime: "19:30" });
    setIsGenerating(true);
  }

  async function submitGenerate(event: FormEvent) {
    event.preventDefault();
    if (!membership) return;
    if (generateForm.weekdays.length === 0) {
      setFormError(new Error("Hãy chọn ít nhất một thứ trong tuần."));
      return;
    }
    if (generateForm.toDate < generateForm.fromDate || generateForm.endTime <= generateForm.startTime) {
      setFormError(new Error("Khoảng ngày hoặc giờ học chưa hợp lệ."));
      return;
    }
    setIsSubmitting(true);
    setFormError(undefined);
    try {
      const { classId: selectedClassId, ...input } = generateForm;
      const result = await generateClassSessions(membership.tenantId, selectedClassId, input);
      setIsGenerating(false);
      toast(`Đã tạo ${result.created} buổi, bỏ qua ${result.skipped} buổi trùng.`);
      await reload();
    } catch (error) {
      setFormError(error);
    } finally {
      setIsSubmitting(false);
    }
  }

  const grouped = useMemo(() => {
    const result = new Map<string, ClassSession[]>();
    for (const item of [...sessions].sort((a, b) => `${a.date}${a.startTime}`.localeCompare(`${b.date}${b.startTime}`))) {
      result.set(item.date, [...(result.get(item.date) ?? []), item]);
    }
    return [...result.entries()];
  }, [sessions]);

  if (isMembershipLoading || !membership) return <Spinner label="Đang tải lịch học" />;

  return (
    <div>
      <PageHeader
        title="Lịch học"
        meta={`${formatDate(weekStart)} – ${formatDate(weekEnd)}`}
        actions={canManage ? <><Button size="sm" variant="secondary" icon="calendar" onClick={openGenerate}>Tạo lịch lặp</Button><Button size="sm" icon="plus" onClick={openCreate}>Tạo buổi</Button></> : undefined}
      />

      <div className="mb-3 flex flex-wrap items-end gap-2">
        <div className="flex items-center gap-1" aria-label="Chuyển tuần">
          <IconButton icon="left" label="Tuần trước" variant="secondary" onClick={() => changeWeek(addDays(weekStart, -7))} />
          <Button size="sm" variant="secondary" onClick={() => changeWeek(toLocalDateInput(new Date()))}>Hôm nay</Button>
          <IconButton icon="right" label="Tuần sau" variant="secondary" onClick={() => changeWeek(addDays(weekStart, 7))} />
        </div>
        <div><label className="sr-only" htmlFor="schedule-date">Chọn ngày trong tuần</label><Input id="schedule-date" type="date" className="w-auto" value={anchor} onChange={(event) => changeWeek(event.target.value)} /></div>
        <div className="min-w-44 flex-1 sm:max-w-64"><label className="sr-only" htmlFor="schedule-class">Lọc theo lớp</label><select id="schedule-class" className="w-full" value={classId} onChange={(event) => { setClassId(event.target.value); setPage(0); }}><option value="">Tất cả lớp</option>{classes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></div>
        <div className="min-w-40"><label className="sr-only" htmlFor="schedule-status">Lọc theo trạng thái</label><select id="schedule-status" className="w-full" value={status} onChange={(event) => { setStatus(event.target.value as ClassSessionStatus | ""); setPage(0); }}><option value="">Tất cả trạng thái</option>{Object.entries(SESSION_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></div>
      </div>

      {loadError ? <div className="mb-3"><ErrorNotice error={loadError} /></div> : null}
      <Card>
        {isLoading ? <div className="p-6"><Spinner label="Đang tải các buổi học" /></div> : grouped.length === 0 ? (
          <div className="p-6 text-center"><p className="font-semibold">Tuần này chưa có buổi học phù hợp.</p><p className="mt-1 text-sm text-muted">Đổi bộ lọc hoặc tạo buổi học mới.</p></div>
        ) : grouped.map(([date, items]) => (
          <section key={date} className="border-b border-line last:border-b-0" aria-labelledby={`schedule-${date}`}>
            <div className="ui-card-header bg-subtle"><h2 id={`schedule-${date}`}>{weekdayLabel(date)}, {formatDate(date)}</h2><span className="text-sm text-muted">{items.length} buổi</span></div>
            <div className="divide-y divide-line">
              {items.map((item) => (
                <article key={item.id} className="flex flex-wrap items-center gap-3 px-4 py-3">
                  <time className="w-28 shrink-0 font-semibold" dateTime={item.startsAt}>{formatTimeRange(item.startTime, item.endTime)}</time>
                  <div className="min-w-48 flex-1">
                    <p className="font-semibold">{item.className}</p>
                    {item.cancelReason || item.note ? <p className="text-sm text-muted">{item.cancelReason ? `Lý do hủy: ${item.cancelReason}` : item.note}</p> : null}
                  </div>
                  <Badge tone={SESSION_TONES[item.status]}>{SESSION_LABELS[item.status]}</Badge>
                  <div className="ml-auto flex items-center gap-1">
                    {canReadAttendance && item.status !== "CANCELLED" ? <Link className={buttonClass("secondary", "sm")} href={`/manage/classes/${item.classId}/sessions/${item.id}/attendance`}>{item.status === "SCHEDULED" && canWriteAttendance ? "Điểm danh" : "Xem điểm danh"}</Link> : null}
                    {canManage && item.status === "SCHEDULED" ? <><IconButton icon="edit" label={`Sửa buổi ${item.className} ngày ${formatDate(item.date)}`} onClick={() => openEdit(item)} /><IconButton icon="ban" label={`Hủy buổi ${item.className} ngày ${formatDate(item.date)}`} variant="danger" onClick={() => { setCancelReason(""); setCancelling(item); }} /></> : null}
                  </div>
                </article>
              ))}
            </div>
          </section>
        ))}
      </Card>
      {!isLoading && total > 0 ? <Pager page={page} size={PAGE_SIZE} total={total} unit="buổi học" onPage={setPage} /> : null}

      {editing ? (
        <Dialog title={editing === "new" ? "Tạo buổi học" : `Sửa buổi ${editing.className}`} onClose={() => { if (!isSubmitting) setEditing(undefined); }}>
          <form className="space-y-4" onSubmit={submitSession}>
            <SessionFields value={sessionForm} classes={classes} includeClass={editing === "new"} disabled={isSubmitting} onChange={setSessionForm} />
            {formError ? <ErrorNotice error={formError} /> : null}
            <div className="flex gap-2"><Button type="submit" icon="save" disabled={isSubmitting || !sessionForm.classId}>{isSubmitting ? "Đang lưu…" : "Lưu buổi học"}</Button><Button variant="secondary" disabled={isSubmitting} onClick={() => setEditing(undefined)}>Hủy</Button></div>
          </form>
        </Dialog>
      ) : null}

      {isGenerating ? (
        <Dialog title="Tạo lịch học lặp" onClose={() => { if (!isSubmitting) setIsGenerating(false); }}>
          <form className="space-y-4" onSubmit={submitGenerate}>
            <div><label className="mb-1 block font-semibold" htmlFor="generate-class">Lớp</label><select id="generate-class" className="w-full" required disabled={isSubmitting} value={generateForm.classId} onChange={(event) => setGenerateForm({ ...generateForm, classId: event.target.value })}><option value="">Chọn lớp</option>{classes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></div>
            <div className="grid gap-4 sm:grid-cols-2"><div><label className="mb-1 block font-semibold" htmlFor="generate-from">Từ ngày</label><Input id="generate-from" type="date" required disabled={isSubmitting} value={generateForm.fromDate} onChange={(event) => setGenerateForm({ ...generateForm, fromDate: event.target.value })} /></div><div><label className="mb-1 block font-semibold" htmlFor="generate-to">Đến ngày</label><Input id="generate-to" type="date" required disabled={isSubmitting} value={generateForm.toDate} onChange={(event) => setGenerateForm({ ...generateForm, toDate: event.target.value })} /></div></div>
            <fieldset disabled={isSubmitting}><legend className="mb-1 font-semibold">Học vào thứ</legend><div className="flex flex-wrap gap-3">{WEEKDAYS.map((day) => <label key={day.value} className="inline-flex min-h-10 items-center gap-2"><input type="checkbox" checked={generateForm.weekdays.includes(day.value)} onChange={(event) => setGenerateForm({ ...generateForm, weekdays: event.target.checked ? [...generateForm.weekdays, day.value] : generateForm.weekdays.filter((value) => value !== day.value) })} />{day.label}</label>)}</div></fieldset>
            <div className="grid gap-4 sm:grid-cols-2"><div><label className="mb-1 block font-semibold" htmlFor="generate-start">Bắt đầu</label><Input id="generate-start" type="time" required disabled={isSubmitting} value={generateForm.startTime} onChange={(event) => setGenerateForm({ ...generateForm, startTime: event.target.value })} /></div><div><label className="mb-1 block font-semibold" htmlFor="generate-end">Kết thúc</label><Input id="generate-end" type="time" required disabled={isSubmitting} value={generateForm.endTime} onChange={(event) => setGenerateForm({ ...generateForm, endTime: event.target.value })} /></div></div>
            <Alert tone="info">Buổi trùng hoặc chồng giờ sẽ được bỏ qua và báo lại sau khi tạo.</Alert>
            {formError ? <ErrorNotice error={formError} /> : null}
            <div className="flex gap-2"><Button type="submit" icon="calendar" disabled={isSubmitting || !generateForm.classId}>{isSubmitting ? "Đang tạo…" : "Tạo lịch"}</Button><Button variant="secondary" disabled={isSubmitting} onClick={() => setIsGenerating(false)}>Hủy</Button></div>
          </form>
        </Dialog>
      ) : null}

      {cancelling ? (
        <ConfirmDialog title={`Hủy buổi ${cancelling.className}`} confirmLabel="Hủy buổi" tone="danger" onCancel={() => setCancelling(undefined)} onConfirm={async () => { await cancelClassSession(membership.tenantId, cancelling.classId, cancelling.id, cancelReason); setCancelling(undefined); toast("Đã hủy buổi học."); await reload(); }}>
          <p>Buổi {formatDate(cancelling.date)}, {formatTimeRange(cancelling.startTime, cancelling.endTime)} sẽ không được điểm danh hoặc tự động tính phí.</p>
          <label className="mt-3 block font-semibold" htmlFor="cancel-reason">Lý do hủy</label><textarea id="cancel-reason" className="mt-1 w-full" maxLength={500} value={cancelReason} onChange={(event) => setCancelReason(event.target.value)} />
        </ConfirmDialog>
      ) : null}
    </div>
  );
}
