"use client";

import type { ReactNode } from "react";

import { PortalShell, type PortalNavItem } from "@/components/portal-shell";
import { useSelectedMembership } from "@/hooks/use-selected-membership";

import { SubscriptionBanner } from "./subscription/subscription-banner";

const nav: Array<PortalNavItem & { permission?: string }> = [
  { href: "/manage", label: "Tổng quan" },
  { href: "/manage/students", label: "Học viên", permission: "student.read" },
  { href: "/manage/students/import", label: "Nhập CSV", permission: "student.create" },
  { href: "/manage/classes", label: "Lớp", permission: "class.read" },
  { href: "/manage/staff", label: "Nhân sự", permission: "membership.manage" },
  { href: "/manage/attendance", label: "Điểm danh", permission: "attendance.read" },
  { href: "/manage/tuition", label: "Chính sách học phí", permission: "tuition.read" },
  { href: "/manage/invoices", label: "Hóa đơn", permission: "tuition.read" },
  { href: "/manage/payments", label: "Phiếu thu", permission: "payment.read" },
  { href: "/manage/reports/receivables", label: "Báo cáo công nợ", permission: "report.read" },
  { href: "/manage/reports/collections", label: "Báo cáo thu tiền", permission: "report.read" },
  { href: "/manage/reports/attendance", label: "Báo cáo chuyên cần", permission: "report.read" },
  { href: "/manage/settings/bank-account", label: "Tài khoản ngân hàng", permission: "payment.read" },
];

export function ManagementShell({ children }: { children: ReactNode }) {
  const { membership, isLoading } = useSelectedMembership();
  const items = isLoading || !membership ? nav : nav.filter((item) => !item.permission || membership.permissions.includes(item.permission));
  return <PortalShell portalName="Management Portal" navItems={items}><SubscriptionBanner />{children}</PortalShell>;
}
