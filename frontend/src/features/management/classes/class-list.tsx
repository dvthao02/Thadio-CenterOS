"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { createClassroom, listClasses } from "@/services/class-service";
import type { Classroom, ClassroomStatus } from "@/types/management";

import { CLASSROOM_STATUS_LABELS as STATUS_LABELS, CLASSROOM_STATUS_TONES } from "./classroom-presenter";

export function ClassList() {
  const [tenantId, setTenantId] = useState("");
  const [items, setItems] = useState<Classroom[]>([]);
  const [status, setStatus] = useState<ClassroomStatus | "">("");
  const [query, setQuery] = useState("");
  const [name, setName] = useState(""); const [subject, setSubject] = useState("");
  const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false);

  const load = useCallback(async (selectedTenantId?: string) => {
    const activeTenantId = selectedTenantId || tenantId;
    if (!activeTenantId) return;
    setIsLoading(true); setError(undefined);
    try { setItems((await listClasses(activeTenantId, { status, q: query, size: 100 })).items); }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [query, status, tenantId]);
  useEffect(() => {
    const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" })); setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0);
    return () => clearTimeout(timer);
  }, [load]);

  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setIsSubmitting(true); setError(undefined);
    try { await createClassroom(tenantId, { name: name.trim(), subject: subject.trim() || undefined }); setName(""); setSubject(""); await load(); }
    catch (reason) { setError(reason); }
    finally { setIsSubmitting(false); }
  }

  return (
    <div>
      <PageHeader title="Lớp học" meta={isLoading ? undefined : `${items.length} lớp`} />
      <Card className="p-4">
        <h2>Tạo lớp</h2>
        <form className="mt-3 grid gap-2 sm:grid-cols-[1fr_1fr_auto]" onSubmit={create}>
          <Input aria-label="Tên lớp" placeholder="Tên lớp" required value={name} onChange={(event) => setName(event.target.value)} />
          <Input aria-label="Môn học" placeholder="Môn học (không bắt buộc)" value={subject} onChange={(event) => setSubject(event.target.value)} />
          <Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang tạo…" : "Tạo lớp"}</Button>
        </form>
      </Card>
      <div className="mt-3 flex flex-col gap-2 sm:flex-row">
        <Input className="sm:max-w-sm" aria-label="Tìm lớp" placeholder="Tìm theo tên lớp" value={query} onChange={(event) => setQuery(event.target.value)} />
        <select aria-label="Lọc trạng thái lớp" value={status} onChange={(event) => setStatus(event.target.value as ClassroomStatus | "")}>
          <option value="">Tất cả trạng thái</option>
          {Object.entries(STATUS_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select>
      </div>
      <div className="mt-3">
        {isLoading ? <Spinner label="Đang tải lớp học" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && items.length === 0 ? <Alert>Chưa có lớp phù hợp.</Alert> : null}
        {items.length ? (
          <div className="ui-table-wrap">
            <table className="ui-table ui-table--stack">
              <thead><tr><th>Tên lớp</th><th>Môn học</th><th>Trạng thái</th></tr></thead>
              <tbody>
                {items.map((item) => (
                  <tr key={item.id}>
                    <td data-label="Tên lớp"><Link className="ui-link" href={`/manage/classes/${item.id}`}>{item.name}</Link></td>
                    <td data-label="Môn học">{item.subject || "Chưa ghi môn học"}</td>
                    <td data-label="Trạng thái"><Badge tone={CLASSROOM_STATUS_TONES[item.status]}>{STATUS_LABELS[item.status]}</Badge></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : null}
      </div>
    </div>
  );
}
