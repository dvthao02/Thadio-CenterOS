"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Card } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { toLocalDateInput } from "@/lib/utils";
import { listSessions } from "@/services/class-service";
import type { ClassSession } from "@/types/management";

export function AttendanceCalendar() {
  const [items, setItems] = useState<ClassSession[]>([]); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { const timer = setTimeout(() => { const tenantId = getSelectedTenantId(); if (!tenantId) { setIsLoading(false); return; } const today = toLocalDateInput(new Date()); listSessions(tenantId, today, today).then((value) => setItems(value.items)).catch(setError).finally(() => setIsLoading(false)); }, 0); return () => clearTimeout(timer); }, []);
  return <div className="mx-auto max-w-5xl"><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Hôm nay</p><h1 className="mt-1 text-3xl font-black">Điểm danh</h1><div className="mt-6">{isLoading ? <Spinner label="Đang tải buổi học hôm nay" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && items.length === 0 ? <Alert>Hôm nay không có buổi học.</Alert> : <div className="grid gap-3 sm:grid-cols-2">{items.map((item) => <Card key={item.id} className="p-5"><h2 className="text-lg font-black">{item.className}</h2><p className="mt-1 text-slate-600">{item.startTime}–{item.endTime} · {item.status === "COMPLETED" ? "Đã chốt" : item.status === "CANCELLED" ? "Đã hủy" : "Chờ điểm danh"}</p>{item.status !== "CANCELLED" ? <Link className="mt-4 inline-flex min-h-11 items-center rounded-xl bg-cyan-800 px-4 py-2 text-sm font-semibold text-white" href={`/manage/classes/${item.classId}/sessions/${item.id}/attendance`}>{item.status === "COMPLETED" ? "Xem điểm danh" : "Mở điểm danh"}</Link> : null}</Card>)}</div>}</div></div>;
}
