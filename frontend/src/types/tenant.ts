export type TenantStatus = "PROVISIONING" | "ACTIVE" | "FAILED" | "SUSPENDED" | "ARCHIVED";
export type ProvisionJobStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";
export type ProvisionErrorCode =
  | "MIGRATION_FAILED"
  | "SCHEMA_CONFLICT"
  | "VERIFICATION_FAILED"
  | "ATTEMPTS_EXCEEDED"
  | "TENANT_STATE_CHANGED"
  | "UNEXPECTED";
export type ReasonCode = "REQUESTED_BY_OWNER" | "NON_PAYMENT" | "POLICY_VIOLATION" | "OTHER";

export interface TenantSummary {
  id: string;
  slug: string;
  name: string;
  status: TenantStatus;
  createdAt: string;
  updatedAt: string;
}

export interface TenantOwner {
  userId: string;
  displayName: string;
}

export interface TenantProvisioning {
  status: ProvisionJobStatus;
  attempts: number;
  errorCode: ProvisionErrorCode | null;
  updatedAt: string;
}

export interface TenantDetail extends TenantSummary {
  owners: TenantOwner[];
  provisioning: TenantProvisioning | null;
}

export interface CreateTenantRequest {
  slug: string;
  name: string;
  ownerIdentifier: string;
}

export const TENANT_STATUSES: TenantStatus[] = [
  "PROVISIONING",
  "ACTIVE",
  "FAILED",
  "SUSPENDED",
  "ARCHIVED",
];
