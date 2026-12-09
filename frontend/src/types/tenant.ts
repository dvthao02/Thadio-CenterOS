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

export const SUBSCRIPTION_FILTERS = ["TRIAL", "ACTIVE", "EXPIRING", "EXPIRED", "NONE"] as const;
export type SubscriptionFilter = (typeof SUBSCRIPTION_FILTERS)[number];

export interface SubscriptionOverviewItem {
  tenantId: string;
  tenantName: string;
  slug: string;
  tenantStatus: TenantStatus;
  planCode: string | null;
  planName: string | null;
  state: SubscriptionState;
  endsOn: string | null;
  daysLeft: number | null;
  contactName: string | null;
  contactPhone: string | null;
}

export interface SubscriptionPlan {
  code: string;
  name: string;
  studentLimit: number | null;
  monthlyPrice: string;
  version: number;
  /** false = ngừng bán: không chọn mới được. */
  isActive: boolean;
}

export interface PlatformSettings {
  trialDays: number;
  trialPlanCode: string;
  expiringDays: number;
  version: number;
  /** Tài khoản nhận phí thuê bao ClassOS; null khi chưa khai. */
  bankBin?: string | null;
  bankName?: string | null;
  bankAccount?: string | null;
  bankAccountName?: string | null;
}

/** Mật khẩu (và mã xác thực hai lớp nếu đã bật) nhập lại cho việc trao quyền. */
export interface IdentityConfirmation {
  password: string;
  mfaCode?: string;
}

export interface TenantMember {
  userId: string;
  displayName: string;
  email: string | null;
  phone: string | null;
  accountStatus: "ACTIVE" | "DISABLED";
  roles: string[];
  customRoles: string[];
  lastSignInAt: string | null;
  hasMfa: boolean;
  otherTenants: number;
}

export interface PasswordLink {
  token: string;
  expiresAt: string;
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

export interface TenantListItem extends TenantSummary {
  ownerName: string | null;
  ownerCount: number;
  planName: string | null;
  subscriptionState: "TRIAL" | "ACTIVE" | "EXPIRED" | null;
  endsOn: string | null;
}

export type TenantSort = "NEWEST" | "OLDEST" | "NAME" | "RECENTLY_UPDATED";

export interface TenantOwner {
  userId: string;
  displayName: string;
  hasSignedIn: boolean;
}

export interface TenantProvisioning {
  status: ProvisionJobStatus;
  attempts: number;
  errorCode: ProvisionErrorCode | null;
  updatedAt: string;
}

export interface TenantDetail extends TenantSummary {
  contactName: string | null;
  contactPhone: string | null;
  contactEmail: string | null;
  version: number;
  owners: TenantOwner[];
  provisioning: TenantProvisioning | null;
}

export interface CreateTenantRequest {
  slug: string;
  name: string;
  ownerIdentifier: string;
  /** Chỉ cần khi chủ chưa có tài khoản. */
  ownerDisplayName?: string;
  /** Bắt buộc true khi định danh đã có tài khoản. */
  useExistingAccount?: boolean;
}

export interface UpdateTenantRequest {
  name: string;
  contactName: string;
  contactPhone: string;
  contactEmail: string;
  version: number;
}

export const TENANT_STATUSES: TenantStatus[] = [
  "PROVISIONING",
  "ACTIVE",
  "FAILED",
  "SUSPENDED",
  "ARCHIVED",
];
