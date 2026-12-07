"use client";

import { useEffect, useState } from "react";

import { Card } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatVndAmount, toLocalDateInput } from "@/lib/utils";
import { listClasses, listSessions } from "@/services/class-service";
import { getReceivables } from "@/services/finance-service";
import { listStudents } from "@/services/student-service";

interface Metric { label: string; value: string; }

export function Dashboard() {
  const [metrics, setMetrics] = useState<Metric[]>([]); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { const timer = setTimeout(() => { const tenantId = getSelectedTenantId(); if (!tenantId) { setIsLoading(false); return; } const today = toLocalDateInput(new Date()); const tasks: Array<Promise<Metric | null>> = [
    listStudents(tenantId, { status: "ACTIVE", page: 0, size: 1 }).then((value) => ({ label: "Học viên đang hoạt động", value: String(value.totalItems) })),
    listClasses(tenantId, { status: "ACTIVE", page: 0, size: 1 }).then((value) => ({ label: "Lớp đang hoạt động", value: String(value.totalItems) })),
    listSessions(tenantId, today, today).then((value) => ({ label: "Buổi học hôm nay", value: String(value.totalItems) })),
    getReceivables(tenantId, { page: 0 }).then((value) => ({ label: "Tổng còn phải thu", value: formatVndAmount(value.totals.outstandingTotal) })),
  ].map((task) => task.catch((error: unknown) => error instanceof ApiError && error.status === 403 ? null : null)); Promise.all(tasks).then((values) => setMetrics(values.filter((value): value is Metric => value !== null))).finally(() => setIsLoading(false)); }, 0); return () => clearTimeout(timer); }, []);
  return <div className="mx-auto max-w-6xl"><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Management Portal</p><h1 className="mt-1 text-3xl font-black">Tổng quan tổ chức</h1>{isLoading ? <div className="mt-8"><Spinner label="Đang tải tổng quan" /></div> : <div className="mt-8 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">{metrics.map((metric) => <Card key={metric.label} className="p-5"><p className="text-sm text-slate-500">{metric.label}</p><p className="mt-2 text-3xl font-black text-cyan-900">{metric.value}</p></Card>)}</div>}</div>;
}
