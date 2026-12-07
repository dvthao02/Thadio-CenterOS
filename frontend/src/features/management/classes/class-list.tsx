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
import { createClassroom, listClasses } from "@/services/class-service";
import type { Classroom, ClassroomStatus } from "@/types/management";

const STATUS_LABELS: Record<ClassroomStatus, string> = { DRAFT: "Bản nháp", ACTIVE: "Đang học", COMPLETED: "Đã kết thúc", ARCHIVED: "Đã lưu trữ" };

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

  return <div className="mx-auto max-w-6xl"><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Vận hành lớp học</p><h1 className="mt-1 text-3xl font-black">Lớp học</h1>
    <Card className="mt-6 p-5"><h2 className="text-lg font-black">Tạo lớp</h2><form className="mt-4 grid gap-3 sm:grid-cols-[1fr_1fr_auto]" onSubmit={create}><Input aria-label="Tên lớp" placeholder="Tên lớp" required value={name} onChange={(event) => setName(event.target.value)} /><Input aria-label="Môn học" placeholder="Môn học (không bắt buộc)" value={subject} onChange={(event) => setSubject(event.target.value)} /><Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang tạo…" : "Tạo lớp"}</Button></form></Card>
    <div className="mt-6 flex flex-col gap-3 sm:flex-row"><Input aria-label="Tìm lớp" placeholder="Tìm theo tên lớp" value={query} onChange={(event) => setQuery(event.target.value)} /><select aria-label="Lọc trạng thái lớp" className="min-h-11 rounded-xl border border-slate-300 bg-white px-3" value={status} onChange={(event) => setStatus(event.target.value as ClassroomStatus | "")}><option value="">Tất cả trạng thái</option>{Object.entries(STATUS_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></div>
    <div className="mt-4">{isLoading ? <Spinner label="Đang tải lớp học" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && items.length === 0 ? <Alert>Chưa có lớp phù hợp.</Alert> : null}<div className="grid gap-3 sm:grid-cols-2">{items.map((item) => <Link key={item.id} href={`/manage/classes/${item.id}`}><Card className="h-full p-5 transition hover:border-cyan-400"><div className="flex justify-between gap-3"><div><h2 className="text-lg font-black">{item.name}</h2><p className="mt-1 text-sm text-slate-600">{item.subject || "Chưa ghi môn học"}</p></div><span className="h-fit rounded-full bg-slate-100 px-2 py-1 text-xs font-bold">{STATUS_LABELS[item.status]}</span></div></Card></Link>)}</div></div>
  </div>;
}
