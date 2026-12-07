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

export type SubscriptionState = "TRIAL" | "ACTIVE" | "EXPIRED" | "NONE";
export type SubscriptionStatus = "TRIAL" | "ACTIVE" | "ENDED" | "CANCELLED";

export interface SubscriptionPlan {
  code: string;
  name: string;
  studentLimit: number | null;
  monthlyPrice: string;
}

export interface SubscriptionRecord {
  id: string;
  planCode: string;
  planName: string;
  status: SubscriptionStatus;
  startedOn: string;
  endsOn: string | null;
  note: string | null;
}

export interface EffectiveSubscription {
  planCode: string;
  planName: string;
  state: SubscriptionState;
  endsOn: string | null;
  studentLimit: number | null;
}

export interface TenantSubscriptionDetail {
  tenantId: string;
  subscription: SubscriptionRecord | null;
  effective: EffectiveSubscription;
  history: SubscriptionRecord[];
}

export interface ChangeSubscriptionRequest {
  planCode: string;
  status: "TRIAL" | "ACTIVE";
  endsOn?: string;
  note?: string;
}

export interface TenantSubscriptionUsage {
  planCode: string;
  planName: string;
  state: SubscriptionState;
  endsOn: string | null;
  daysLeft: number | null;
  studentLimit: number | null;
  activeStudents: number;
}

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
