"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, buttonClass } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Icon } from "@/components/ui/icon";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
import { useToast } from "@/components/ui/toast";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatDate, formatTimeRange, toLocalDateInput } from "@/lib/utils";
import { createClassroom, listClassOverview } from "@/services/class-service";
import type { ClassCard, ClassroomStatus } from "@/types/management";

import { ClassDetail } from "./class-detail";
import { CLASSROOM_STATUS_LABELS as STATUS_LABELS, CLASSROOM_STATUS_TONES } from "./classroom-presenter";

type Filter = ClassroomStatus | "ALL";

const TABS: Array<{ id: Filter; label: string }> = [
  { id: "ALL", label: "Tất cả" },
  ...(Object.keys(STATUS_LABELS) as ClassroomStatus[]).map((status) => ({ id: status, label: STATUS_LABELS[status] })),
];

const sessionHref = (classId: string, sessionId: string) => `/manage/classes/${classId}/sessions/${sessionId}/attendance`;

export function ClassList() {
  const { membership } = useSelectedMembership();
  const [filter, setFilter] = useState<Filter>("ALL");
  const [query, setQuery] = useState("");
  const [items, setItems] = useState<ClassCard[]>([]);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [isCreating, setIsCreating] = useState(false);
  const [viewing, setViewing] = useState<Pick<ClassCard, "id" | "name">>();

  const load = useCallback(async () => {
    const tenantId = getSelectedTenantId();
    setIsLoading(true); setError(undefined);
    if (!tenantId) {
      setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" }));
      setIsLoading(false);
      return;
    }
    try {
      const page = await listClassOverview(tenantId, { status: filter === "ALL" ? "" : filter, q: query, size: 100 });
      setItems(page.items); setTotal(page.totalItems);
    }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [filter, query]);

  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);

  const can = (permission: string) => membership?.permissions.includes(permission) ?? false;
  const today = toLocalDateInput(new Date());
  const showTeachers = items.some((item) => item.teacherNames !== null);

  return (
    <div>
      <PageHeader
        title="Lớp học"
        meta={isLoading ? undefined : `${total} lớp`}
        actions={can("class.manage") ? <Button icon="plus" onClick={() => setIsCreating(true)}>Tạo lớp</Button> : null}
      />
      <Tabs label="Trạng thái lớp" items={TABS} active={filter} onChange={setFilter} />
      <Input className="mt-3 sm:max-w-sm" type="search" aria-label="Tìm lớp" placeholder="Tìm theo tên lớp" value={query} onChange={(event) => setQuery(event.target.value)} />
      <div className="mt-3" aria-live="polite">
        {isLoading && !items.length ? <Spinner label="Đang tải lớp học" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && items.length === 0 ? (
          <Alert>{filter === "ALL" && !query ? "Chưa có lớp nào. Tạo lớp đầu tiên rồi ghi danh học viên để bắt đầu điểm danh." : "Không có lớp phù hợp."}</Alert>
        ) : null}
        {items.length ? (
          <div className="ui-table-wrap">
            <table className="ui-table ui-table--stack">
              <thead>
                <tr><th>Lớp</th><th className="ui-num">Sĩ số</th>{showTeachers ? <th>Giáo viên</th> : null}<th>Buổi tiếp theo</th><th>Trạng thái</th><th><span className="sr-only">Thao tác</span></th></tr>
              </thead>
              <tbody>
                {items.map((item) => (
                  <tr key={item.id} className="ui-row-open" onClick={rowOpen(() => setViewing(item))}>
                    <td data-label="Lớp">
                      <span>
                        <DrawerLink className="ui-link" href={`/manage/classes/${item.id}`} onOpen={() => setViewing(item)}>{item.name}</DrawerLink>
                        {item.subject ? <span className="block text-xs text-muted">{item.subject}</span> : null}
                      </span>
                    </td>
                    <td className="ui-num" data-label="Sĩ số">{item.studentCount}</td>
                    {showTeachers ? <td data-label="Giáo viên">{item.teacherNames?.length ? item.teacherNames.join(", ") : <span className="text-muted">Chưa phân công</span>}</td> : null}
                    <td data-label="Buổi tiếp theo">
                      <span>
                        {item.nextSession
                          ? <>{item.nextSession.date === today ? <strong>Hôm nay</strong> : formatDate(item.nextSession.date)} · {formatTimeRange(item.nextSession.startTime, item.nextSession.endTime)}</>
                          : <span className="text-muted">Chưa có lịch</span>}
                        {item.pendingSessionCount && item.oldestPendingSession ? (
                          <Link className="block text-xs font-medium text-danger hover:underline" href={sessionHref(item.id, item.oldestPendingSession.id)}>
                            {item.pendingSessionCount} buổi đã qua chưa chốt
                          </Link>
                        ) : null}
                      </span>
                    </td>
                    <td data-label="Trạng thái"><Badge tone={CLASSROOM_STATUS_TONES[item.status]}>{STATUS_LABELS[item.status]}</Badge></td>
                    <td className="ui-num">
                      {item.nextSession?.date === today && can("attendance.write")
                        ? <Link className={buttonClass("primary", "sm")} href={sessionHref(item.id, item.nextSession.id)}><Icon name="check" />Điểm danh</Link>
                        : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : null}
      </div>
      {viewing ? (
        <Dialog size="wide" key={viewing.id} title={viewing.name} fullHref={`/manage/classes/${viewing.id}`} onClose={() => { setViewing(undefined); void load(); }}>
          <ClassDetail classId={viewing.id} onRenamed={(name) => setViewing({ id: viewing.id, name })} />
        </Dialog>
      ) : null}
      {isCreating ? <CreateClassDialog onClose={() => setIsCreating(false)} onCreated={(created) => { setIsCreating(false); setViewing(created); void load(); }} /> : null}
    </div>
  );
}

function CreateClassDialog({ onClose, onCreated }: { onClose: () => void; onCreated: (created: Pick<ClassCard, "id" | "name">) => void }) {
  const toast = useToast();
  const [name, setName] = useState("");
  const [subject, setSubject] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const tenantId = getSelectedTenantId();
    if (!tenantId) return;
    setIsSubmitting(true); setError(undefined);
    try {
      const created = await createClassroom(tenantId, { name: name.trim(), subject: subject.trim() || undefined });
      toast("Đã tạo lớp.");
      onCreated(created);
    }
    catch (reason) { setError(reason); setIsSubmitting(false); }
  }

  return (
    <Dialog title="Tạo lớp" onClose={onClose}>
      <form className="grid gap-3" onSubmit={create}>
        <label className="grid gap-1 text-sm font-semibold">Tên lớp<Input required maxLength={150} value={name} onChange={(event) => setName(event.target.value)} /></label>
        <label className="grid gap-1 text-sm font-semibold">Môn học (không bắt buộc)<Input maxLength={100} value={subject} onChange={(event) => setSubject(event.target.value)} /></label>
        {error ? <ErrorNotice error={error} /> : null}
        <div><Button type="submit" icon="done" disabled={isSubmitting}>{isSubmitting ? "Đang tạo…" : "Tạo lớp"}</Button></div>
      </form>
    </Dialog>
  );
}
