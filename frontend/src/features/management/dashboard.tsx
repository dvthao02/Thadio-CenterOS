"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { buttonClass } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Icon, type IconName } from "@/components/ui/icon";
import { DrawerLink } from "@/components/ui/layers";
import { MonthlyBars } from "@/components/ui/monthly-bars";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { formatDate, formatTimeRange, formatVndAmount, toLocalDateInput } from "@/lib/utils";
import { listClasses, listSessions } from "@/services/class-service";
import { getReceivables, listInvoices } from "@/services/finance-service";
import { getCollectionsReport } from "@/services/report-service";
import { listStudents } from "@/services/student-service";
import type { ClassSession, CollectionsReport, ReceivablesReport } from "@/types/management";
import type { Membership } from "@/types/auth";

import { PaymentDrawer } from "./finance/payment-form";
import { CreateStudentForm } from "./students/create-student-form";

const CHART_MONTHS = 6;
/** Lịch cho xem tối đa 93 ngày một lần; buổi chưa chốt cũ hơn khoảng này vẫn thấy ở danh sách lớp. */
const PENDING_LOOKBACK_DAYS = 92;
const SESSION_STATUS = { COMPLETED: "Đã chốt", CANCELLED: "Đã hủy", SCHEDULED: "Chờ điểm danh" } as const;

interface Overview {
  students?: number;
  classes?: number;
  today?: ClassSession[];
  pending?: { total: number; items: ClassSession[] };
  drafts?: number;
  receivables?: ReceivablesReport;
  collections?: CollectionsReport;
  months: string[];
}

function daysAgo(days: number): string {
  const date = new Date();
  date.setDate(date.getDate() - days);
  return toLocalDateInput(date);
}

function recentMonths(): string[] {
  const now = new Date();
  return Array.from({ length: CHART_MONTHS }, (_, index) => toLocalDateInput(new Date(now.getFullYear(), now.getMonth() - (CHART_MONTHS - 1 - index), 1)).slice(0, 7));
}

/** Chỉ gọi những gì vai hiện tại được phép; phần không được phép không xuất hiện trên màn hình. */
async function loadOverview(membership: Membership, onError: (reason: unknown) => void): Promise<Overview> {
  const tenantId = membership.tenantId;
  const can = (permission: string) => membership.permissions.includes(permission);
  const when = <T,>(permission: string, load: () => Promise<T>): Promise<T | undefined> =>
    can(permission) ? load().catch((reason: unknown) => { onError(reason); return undefined; }) : Promise.resolve(undefined);
  const months = recentMonths();
  const today = toLocalDateInput(new Date());
  const [students, classes, todaySessions, pending, drafts, receivables, collections] = await Promise.all([
    when("student.read", () => listStudents(tenantId, { status: "ACTIVE", size: 1 })),
    when("class.read", () => listClasses(tenantId, { status: "ACTIVE", size: 1 })),
    when("class.read", () => listSessions(tenantId, today, today)),
    when("attendance.write", () => listSessions(tenantId, daysAgo(PENDING_LOOKBACK_DAYS), daysAgo(1), "SCHEDULED")),
    when("tuition.finalize", () => listInvoices(tenantId, { status: "DRAFT" })),
    when("report.read", () => getReceivables(tenantId, { size: 5 })),
    when("report.read", () => getCollectionsReport(tenantId, `${months[0]}-01`, today)),
  ]);
  return {
    students: students?.totalItems,
    classes: classes?.totalItems,
    today: todaySessions?.items,
    pending: pending ? { total: pending.totalItems, items: pending.items } : undefined,
    drafts: drafts?.totalItems,
    receivables,
    collections,
    months,
  };
}

const attendanceHref = (session: ClassSession) => `/manage/classes/${session.classId}/sessions/${session.id}/attendance`;

export function Dashboard() {
  const { membership, isLoading: isMembershipLoading } = useSelectedMembership();
  const [overview, setOverview] = useState<Overview>();
  const [error, setError] = useState<unknown>();
  const [isAddingStudent, setIsAddingStudent] = useState(false);
  const [paying, setPaying] = useState<{ studentId?: string }>();
  // Tăng sau khi ghi dữ liệu trong ngăn để số liệu phía sau được đọc lại.
  const [version, setVersion] = useState(0);

  useEffect(() => {
    if (!membership) return;
    let isCurrent = true;
    loadOverview(membership, (reason) => { if (isCurrent) setError(reason); }).then((value) => { if (isCurrent) setOverview(value); });
    return () => { isCurrent = false; };
  }, [membership, version]);

  const can = (permission: string) => membership?.permissions.includes(permission) ?? false;

  if (isMembershipLoading || (membership && !overview)) return <Spinner label="Đang tải tổng quan" />;
  if (!overview) return null;

  const { students, classes, today, pending, drafts, receivables, collections, months } = overview;
  const collected = collections ? months.map((month) => ({ month, amount: collections.items.find((item) => item.month === month)?.totalAmount ?? "0" })) : undefined;
  const debtors = receivables?.totals.studentCount ?? 0;

  const tasks: Array<{ href: string; icon: IconName; title: string; note: string }> = [];
  if (pending?.total) {
    tasks.push({
      href: attendanceHref(pending.items[0]), icon: "check", title: `${pending.total} buổi đã qua chưa chốt điểm danh`,
      note: `Cũ nhất: ${pending.items[0].className}, ngày ${formatDate(pending.items[0].date)}. Chưa chốt thì buổi đó chưa được tính học phí.`,
    });
  }
  if (drafts) tasks.push({ href: "/manage/invoices?status=DRAFT", icon: "invoice", title: `${drafts} hóa đơn nháp chờ phát hành`, note: "Phát hành xong mới ghi nhận được công nợ." });
  if (debtors) tasks.push({ href: "/manage/reports/receivables", icon: "wallet", title: `${debtors} học viên còn nợ học phí`, note: "Mở công nợ để nhắc phí hoặc thu tiền." });
  const showTasks = can("attendance.write") || can("tuition.finalize") || can("report.read");

  return (
    <div>
      <PageHeader
        title="Tổng quan"
        meta={membership?.tenantName ?? membership?.slug}
        actions={<>
          {can("class.read") ? <Link className={buttonClass("secondary", "sm")} href="/manage/schedule"><Icon name="calendar" />Lịch học</Link> : null}
          {can("student.create") ? <DrawerLink className={buttonClass("secondary", "sm")} href="/manage/students/new" onOpen={() => setIsAddingStudent(true)}><Icon name="userPlus" />Thêm học viên</DrawerLink> : null}
          {can("payment.record") ? <DrawerLink className={buttonClass("primary", "sm")} href="/manage/payments" onOpen={() => setPaying({})}><Icon name="wallet" />Ghi nhận thu tiền</DrawerLink> : null}
        </>}
      />
      {error ? <div className="mb-3"><ErrorNotice error={error} /></div> : null}
      {isAddingStudent ? (
        <Dialog title="Thêm học viên" onClose={() => setIsAddingStudent(false)}>
          <CreateStudentForm onCreated={() => { setIsAddingStudent(false); setVersion((value) => value + 1); }} onCancel={() => setIsAddingStudent(false)} />
        </Dialog>
      ) : null}
      {paying && membership ? <PaymentDrawer tenantId={membership.tenantId} studentId={paying.studentId} onRecorded={() => setVersion((value) => value + 1)} onClose={() => setPaying(undefined)} /> : null}

      <section className="ui-kpi-grid" aria-label="Chỉ số chính">
        {receivables ? <Link href="/manage/reports/receivables" className="ui-kpi"><span>Còn phải thu</span><strong className={debtors ? "text-danger" : undefined}>{formatVndAmount(receivables.totals.outstandingTotal)}</strong></Link> : null}
        {collected ? <Link href="/manage/reports/collections" className="ui-kpi"><span>Đã thu tháng này</span><strong>{formatVndAmount(collected[collected.length - 1].amount)}</strong></Link> : null}
        {students !== undefined ? <Link href="/manage/students" className="ui-kpi"><span>Học viên đang học</span><strong>{students}</strong></Link> : null}
        {classes !== undefined ? <Link href="/manage/classes" className="ui-kpi"><span>Lớp đang hoạt động</span><strong>{classes}</strong></Link> : null}
      </section>

      <div className={`mt-3 ${receivables ? "ui-dashboard" : "grid gap-3"}`}>
        <div className="grid content-start gap-3">
          {showTasks ? (
            <Card>
              <div className="ui-card-header"><h2>Việc cần làm</h2></div>
              {tasks.length ? (
                <div className="ui-list">
                  {tasks.map((task) => <Link key={task.title} href={task.href}><Icon name={task.icon} /><span><strong className="font-medium">{task.title}</strong><small>{task.note}</small></span></Link>)}
                </div>
              ) : <p className="px-4 py-3 text-sm text-muted">Không còn việc tồn đọng.</p>}
            </Card>
          ) : null}
          {today ? (
            <Card>
              <div className="ui-card-header"><h2>Buổi học hôm nay</h2><span className="text-sm text-muted">{today.length} buổi</span></div>
              {today.length === 0 ? (
                <p className="px-4 py-3 text-sm text-muted">Hôm nay không có buổi học. {can("class.read") ? <Link className="ui-link" href="/manage/schedule">Mở lịch học</Link> : null}</p>
              ) : (
                <div className="ui-list">
                  {today.map((session) => (
                    <Link key={session.id} href={attendanceHref(session)}>
                      <Icon name="check" />
                      <span><strong className="font-medium">{session.className}</strong><small>{formatTimeRange(session.startTime, session.endTime)} · {SESSION_STATUS[session.status]}</small></span>
                    </Link>
                  ))}
                </div>
              )}
            </Card>
          ) : null}
          {collected ? (
            <Card className="p-4">
              <h2>Học phí đã thu {CHART_MONTHS} tháng</h2>
              <MonthlyBars label="Biểu đồ học phí đã thu theo tháng" months={collected} emptyText="Chưa ghi nhận khoản thu nào. Biểu đồ sẽ hiện khi có phiếu thu đầu tiên." />
            </Card>
          ) : null}
        </div>
        {receivables ? (
          <aside className="content-start">
            <Card>
              <div className="ui-card-header"><h2>Nợ nhiều nhất</h2><Link className="ui-link" href="/manage/reports/receivables">Xem tất cả</Link></div>
              {receivables.items.length ? (
                <ul className="divide-y divide-line">
                  {receivables.items.map((item) => (
                    <li key={item.studentId} className="flex items-center justify-between gap-3 px-4 py-2 text-sm">
                      {can("payment.record")
                        ? <DrawerLink className="ui-link min-w-0 truncate" href={`/manage/payments?studentId=${item.studentId}`} onOpen={() => setPaying({ studentId: item.studentId })}>{item.studentName}</DrawerLink>
                        : <Link className="ui-link min-w-0 truncate" href={`/manage/students/${item.studentId}`}>{item.studentName}</Link>}
                      <span className="shrink-0 font-semibold">{formatVndAmount(item.outstandingTotal)}</span>
                    </li>
                  ))}
                </ul>
              ) : <p className="px-4 py-3 text-sm text-muted">Không có học viên nào nợ.</p>}
            </Card>
          </aside>
        ) : null}
      </div>
    </div>
  );
}
