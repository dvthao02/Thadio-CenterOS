export const TENANT_TABS = [
  { id: "overview", label: "Tổng quan" },
  { id: "billing", label: "Gói và thu phí" },
  { id: "people", label: "Người dùng" },
  { id: "care", label: "Chăm sóc" },
  { id: "audit", label: "Nhật ký" },
] as const;

export type TenantTab = (typeof TENANT_TABS)[number]["id"];

/** Giá trị `?tab=` lạ thì về Tổng quan. */
export function toTenantTab(value: string | undefined): TenantTab {
  return TENANT_TABS.find((tab) => tab.id === value)?.id ?? "overview";
}
