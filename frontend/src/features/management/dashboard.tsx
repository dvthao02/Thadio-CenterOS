"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { Card } from "@/components/ui/card";
import { Icon, type IconName } from "@/components/ui/icon";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatVndAmount, toLocalDateInput } from "@/lib/utils";
import { listClasses, listSessions } from "@/services/class-service";
import { getReceivables } from "@/services/finance-service";
import { listStudents } from "@/services/student-service";
import type { ClassSession } from "@/types/management";

interface Metric { label: string; value: string; href: string; }

const QUICK_ACTIONS: Array<{ href: string; label: string; icon: IconName; permission: string }> = [
  { href: "/manage/students/new", label: "Thêm học viên", icon: "plus", permission: "student.create" },
  { href: "/manage/classes", label: "Tạo lớp", icon: "book", permission: "class.manage" },
  { href: "/manage/invoices", label: "Lập hóa đơn", icon: "invoice", permission: "tuition.manage" },
  { href: "/manage/payments", label: "Ghi nhận thu tiền", icon: "wallet", permission: "payment.record" },
];

export function Dashboard() {
  const { membership } = useSelectedMembership();
  const [metrics, setMetrics] = useState<Metric[]>([]);
  const [sessions, setSessions] = useState<ClassSession[]>();
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    const timer = setTimeout(() => {
      const tenantId = getSelectedTenantId();
      if (!tenantId) { setIsLoading(false); return; }
      const today = toLocalDateInput(new Date());
      const tasks: Array<Promise<Metric | null>> = [
        listStudents(tenantId, { status: "ACTIVE", page: 0, size: 1 }).then((value) => ({ label: "Học viên đang hoạt động", value: String(value.totalItems), href: "/manage/students" })),
        listClasses(tenantId, { status: "ACTIVE", page: 0, size: 1 }).then((value) => ({ label: "Lớp đang hoạt động", value: String(value.totalItems), href: "/manage/classes" })),
        listSessions(tenantId, today, today).then((value) => {
          setSessions(value.items);
          return { label: "Buổi học hôm nay", value: String(value.totalItems), href: "/manage/attendance" };
        }),
        getReceivables(tenantId, { page: 0 }).then((value) => ({ label: "Tổng còn phải thu", value: formatVndAmount(value.totals.outstandingTotal), href: "/manage/reports/receivables" })),
      // Chỉ số không đọc được (thường do thiếu quyền) thì ẩn riêng ô đó.
      ].map((task) => task.catch(() => null));
      Promise.all(tasks)
        .then((values) => setMetrics(values.filter((value): value is Metric => value !== null)))
        .finally(() => setIsLoading(false));
    }, 0);
    return () => clearTimeout(timer);
  }, []);

  const quickActions = QUICK_ACTIONS.filter((action) => membership?.permissions.includes(action.permission));

  return (
    <div>
      <PageHeader title="Bảng điều khiển" meta={membership ? membership.slug : undefined} />
      {isLoading ? <Spinner label="Đang tải tổng quan" /> : (
        <div className={quickActions.length ? "ui-dashboard" : "grid gap-3"}>
          <div className="grid content-start gap-3">
            <section className="ui-kpi-grid" aria-label="Chỉ số chính">
              {metrics.map((metric) => (
                <Link key={metric.label} href={metric.href} className="ui-kpi">
                  <span>{metric.label}</span>
                  <strong>{metric.value}</strong>
                </Link>
              ))}
            </section>
            {sessions ? (
              <Card>
                <div className="ui-card-header"><h2>Buổi học hôm nay</h2><Link className="ui-link" href="/manage/attendance">Điểm danh</Link></div>
                {sessions.length === 0 ? <p className="px-4 py-3 text-muted">Hôm nay không có buổi học.</p> : (
                  <div className="ui-list">
                    {sessions.map((item) => (
                      <Link key={item.id} href={`/manage/classes/${item.classId}/sessions/${item.id}/attendance`}>
                        <Icon name="check" />
                        <span>
                          <strong className="font-medium">{item.className}</strong>
                          <small>{item.startTime}–{item.endTime} · {item.status === "COMPLETED" ? "Đã chốt" : item.status === "CANCELLED" ? "Đã hủy" : "Chờ điểm danh"}</small>
                        </span>
                      </Link>
                    ))}
                  </div>
                )}
              </Card>
            ) : null}
          </div>
          {quickActions.length ? (
            <aside className="content-start">
              <Card>
                <div className="ui-card-header"><h2>Tạo nhanh</h2></div>
                <div className="ui-list">
                  {quickActions.map((action) => <Link key={action.href} href={action.href}><Icon name={action.icon} /><span>{action.label}</span></Link>)}
                </div>
              </Card>
            </aside>
          ) : null}
        </div>
      )}
    </div>
  );
}
