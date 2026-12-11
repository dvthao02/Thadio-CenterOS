"use client";

import Link from "next/link";

import { Alert } from "@/components/ui/alert";
import { Card } from "@/components/ui/card";
import { Icon } from "@/components/ui/icon";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";

const reports = [
  { href: "/manage/reports/receivables", title: "Công nợ học phí", description: "Khoản còn phải thu theo học viên để theo dõi và nhắc phí." },
  { href: "/manage/reports/collections", title: "Thu tiền", description: "Tổng hợp số tiền đã thu theo thời gian và phương thức." },
  { href: "/manage/reports/attendance", title: "Chuyên cần", description: "Tỷ lệ có mặt, đi muộn và vắng của lớp, học viên." },
] as const;

export function ReportHub() {
  const { membership, isLoading } = useSelectedMembership();
  if (isLoading) return <Spinner label="Đang tải báo cáo" />;
  if (!membership?.permissions.includes("report.read")) return <Alert tone="warning">Bạn không có quyền xem báo cáo.</Alert>;

  return (
    <div>
      <PageHeader title="Báo cáo" meta="Theo dõi vận hành trung tâm" />
      <div className="grid gap-3 md:grid-cols-3">
        {reports.map((report) => (
          <Link key={report.href} href={report.href} className="ui-card-link">
            <Card className="h-full p-4"><Icon name="chart" /><h2 className="mt-3">{report.title}</h2><p className="mt-1 text-sm text-muted">{report.description}</p><span className="ui-link mt-3 inline-block">Mở báo cáo</span></Card>
          </Link>
        ))}
      </div>
    </div>
  );
}
