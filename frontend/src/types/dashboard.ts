import type { SubscriptionOverviewItem } from "./tenant";

export interface PlatformDashboard {
  tenants: { active: number; provisioning: number; failed: number; suspended: number; createdLast30Days: number };
  subscriptions: { trial: number; active: number; expiring: number; expired: number; expiringDays: number };
  upcoming: SubscriptionOverviewItem[];
}
