import { apiRequest } from "@/lib/api-client";
import type { PlatformDashboard } from "@/types/dashboard";

export function getPlatformDashboard(): Promise<PlatformDashboard> {
  return apiRequest("/api/v1/platform/dashboard");
}
