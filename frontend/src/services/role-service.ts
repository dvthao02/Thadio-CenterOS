import { apiRequest } from "@/lib/api-client";
import type { RoleMatrix } from "@/types/role";

export function getRoleMatrix(): Promise<RoleMatrix> {
  return apiRequest("/api/v1/platform/roles");
}
