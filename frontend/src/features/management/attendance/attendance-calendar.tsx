"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { buttonClass } from "@/components/ui/button";
import { Icon } from "@/components/ui/icon";
import { Spinner } from "@/components/ui/spinner";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatTimeRange, toLocalDateInput } from "@/lib/utils";
import { listSessions } from "@/services/class-service";
import type { ClassSession } from "@/types/management";

export function AttendanceCalendar() {
  const [items, setItems] = useState<ClassSession[]>([]); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { const timer = setTimeout(() => { const tenantId = getSelectedTenantId(); if (!tenantId) { setIsLoading(false); return; } const today = toLocalDateInput(new Date()); listSessions(tenantId, today, today).then((value) => setItems(value.items)).catch(setError).finally(() => setIsLoading(false)); }, 0); return () => clearTimeout(timer); }, []);
  return <div><PageHeader title="Điểm danh" meta="Các buổi học hôm nay" /><div>{isLoading ? <Spinner label="Đang tải buổi học hôm nay" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && items.length === 0 ? <Alert>Hôm nay không có buổi học.</Alert> : <div className="grid gap-3 sm:grid-cols-2">{items.map((item) => <Card key={item.id} className="p-5"><h2>{item.className}</h2><p className="mt-1 text-muted">{formatTimeRange(item.startTime, item.endTime)} · {item.status === "COMPLETED" ? "Đã chốt" : item.status === "CANCELLED" ? "Đã hủy" : "Chờ điểm danh"}</p>{item.status !== "CANCELLED" ? <Link className={buttonClass("primary", "md", "mt-3")} href={`/manage/classes/${item.classId}/sessions/${item.id}/attendance`}><Icon name={item.status === "COMPLETED" ? "eye" : "check"} />{item.status === "COMPLETED" ? "Xem điểm danh" : "Mở điểm danh"}</Link> : null}</Card>)}</div>}</div></div>;
}
