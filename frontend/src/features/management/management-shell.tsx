"use client";

import Link from "next/link";
import type { ReactNode } from "react";

import { PortalShell, type PortalNavItem } from "@/components/portal-shell";
import { buttonClass } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { useSelectedMembership } from "@/hooks/use-selected-membership";

import { AnnouncementBanner } from "./announcements/announcement-banner";
import { membershipRoleLabel } from "./staff/staff-presenter";
import { SubscriptionBanner } from "./subscription/subscription-banner";

const nav: Array<PortalNavItem & { permission?: string }> = [
  { href: "/manage", label: "Tổng quan", icon: "home", group: "Công việc" },
  { href: "/manage/attendance", label: "Điểm danh", icon: "check", group: "Công việc", permission: "attendance.read" },
  { href: "/manage/students", label: "Học viên", icon: "users", group: "Đào tạo", permission: "student.read" },
  { href: "/manage/students/import", label: "Nhập CSV", icon: "upload", group: "Đào tạo", permission: "student.create" },
  { href: "/manage/classes", label: "Lớp", icon: "book", group: "Đào tạo", permission: "class.read" },
  { href: "/manage/staff", label: "Nhân sự", icon: "staff", group: "Đào tạo", permission: "membership.manage" },
  { href: "/manage/tuition", label: "Chính sách học phí", icon: "tag", group: "Học phí", permission: "tuition.read" },
  { href: "/manage/collection", label: "Thu theo đợt", icon: "bell", group: "Học phí", permission: "tuition.read" },
  { href: "/manage/invoices", label: "Hóa đơn", icon: "invoice", group: "Học phí", permission: "tuition.read" },
  { href: "/manage/payments", label: "Phiếu thu", icon: "wallet", group: "Học phí", permission: "payment.read" },
  { href: "/manage/reports/receivables", label: "Báo cáo công nợ", icon: "chart", group: "Báo cáo", permission: "report.read" },
  { href: "/manage/reports/collections", label: "Báo cáo thu tiền", icon: "chart", group: "Báo cáo", permission: "report.read" },
  { href: "/manage/reports/attendance", label: "Báo cáo chuyên cần", icon: "chart", group: "Báo cáo", permission: "report.read" },
  { href: "/manage/settings/bank-account", label: "Tài khoản ngân hàng", icon: "bank", group: "Cài đặt", permission: "payment.read" },
];

export function ManagementShell({ children }: { children: ReactNode }) {
  const { membership, isLoading } = useSelectedMembership();
  const items = isLoading || !membership ? nav : nav.filter((item) => !item.permission || membership.permissions.includes(item.permission));
  const roleLabel = membership ? membershipRoleLabel(membership) : "";
  return (
    <PortalShell
      portalName="Management Portal"
      navItems={items}
      roleLabel={roleLabel || "Management Portal"}
      context={
        <Link href="/select-organization" className="ui-topbar__chip">
          <span>{membership?.slug ?? "Chọn tổ chức"}</span>
          {membership ? <small>Đổi tổ chức</small> : null}
        </Link>
      }
      banner={<><AnnouncementBanner /><SubscriptionBanner /></>}
    >
      {!isLoading && !membership ? (
        <Card className="p-6">
          <h1>Chưa chọn tổ chức</h1>
          <p className="mt-1 text-sm text-muted">Chọn trung tâm bạn muốn làm việc để xem học viên, lớp và học phí.</p>
          <Link className={buttonClass("primary", "md", "mt-3")} href="/select-organization">Chọn tổ chức</Link>
        </Card>
      ) : children}
    </PortalShell>
  );
}
