import type { ProblemDetails } from "@/types/api";

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly traceId?: string;
  readonly problem?: ProblemDetails;

  constructor(options: {
    message: string;
    status?: number;
    code?: string;
    traceId?: string;
    problem?: ProblemDetails;
    cause?: unknown;
  }) {
    super(options.message, { cause: options.cause });
    this.name = "ApiError";
    this.status = options.status ?? 0;
    this.code = options.code ?? "UNKNOWN_ERROR";
    this.traceId = options.traceId;
    this.problem = options.problem;
  }
}

const FRIENDLY_MESSAGES: Record<string, string> = {
  INVALID_CREDENTIALS:
    "Thông tin đăng nhập chưa đúng hoặc tài khoản đang bị khóa tạm thời. Hãy kiểm tra lại hoặc thử sau 15 phút.",
  MFA_REQUIRED: "Tài khoản này cần mã xác thực hai lớp để đăng nhập.",
  INVALID_MFA_CODE: "Mã xác thực không đúng, đã được dùng hoặc đã hết hạn. Vui lòng nhập mã khác.",
  MFA_ENROLLMENT_REQUIRED: "Tài khoản quản trị cần bật xác thực hai lớp để tiếp tục.",
  UNAUTHENTICATED: "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.",
  PORTAL_ACCESS_DENIED: "Tài khoản này không có quyền vào cổng này. Hãy dùng đúng địa chỉ cổng của bạn (admin., center. hoặc parent.).",
  ACCESS_DENIED: "Bạn không có quyền thực hiện thao tác này.",
  CSRF_REJECTED: "Phiên bảo vệ yêu cầu đã hết hạn. Vui lòng thử lại.",
  SLUG_UNAVAILABLE: "Đường dẫn tổ chức đã được dùng hoặc thuộc danh sách dành riêng.",
  VALIDATION_FAILED: "Thông tin chưa hợp lệ. Vui lòng kiểm tra các trường đã nhập.",
  RESOURCE_NOT_FOUND: "Không tìm thấy dữ liệu được yêu cầu.",
  TENANT_NOT_FOUND: "Không tìm thấy tổ chức hoặc bạn không có quyền truy cập.",
  TENANT_UNAVAILABLE: "Tổ chức hiện không sẵn sàng để truy cập.",
  NETWORK_ERROR: "Không thể kết nối tới máy chủ. Hãy kiểm tra mạng và thử lại.",
  CSRF_TOKEN_MISSING: "Không nhận được mã bảo vệ yêu cầu. Vui lòng tải lại trang.",
  TENANT_REQUIRED: "Bạn chưa chọn tổ chức. Hãy quay lại màn hình chọn tổ chức.",
  PASSWORD_CONFIRMATION_MISMATCH: "Mật khẩu nhập lại chưa khớp.",
  CSV_TOO_LARGE: "Tệp CSV vượt quá giới hạn 1 MB.",
  CSV_READ_FAILED: "Không thể đọc tệp đã chọn. Hãy chọn lại tệp CSV UTF-8.",
  RESOURCE_CONFLICT: "Dữ liệu đã thay đổi. Hãy tải lại và thử lại.",
  ACCOUNT_EXISTS: "Email hoặc số điện thoại này đã có tài khoản.",
  NOTHING_TO_BILL: "Không có khoản học phí nào để lập hóa đơn.",
  PAYMENT_EXCEEDS_OUTSTANDING: "Số tiền thu vượt quá số còn phải thu.",
  IDEMPOTENCY_KEY_REUSED: "Yêu cầu thu tiền đã được dùng cho nội dung khác. Hãy tạo khoản thu mới.",
  PLAN_LIMIT_REACHED: "Đã đạt giới hạn gói: lưu trữ bớt học viên hoặc liên hệ nâng cấp.",
  LAST_OWNER_REQUIRED: "Tổ chức phải còn ít nhất một Chủ sở hữu.",
  RATE_LIMITED: "Bạn thao tác quá nhanh. Hãy chờ một lát rồi thử lại.",
};

/** Các mã mà máy chủ viết lý do cụ thể (tiếng Việt) vào detail; câu chung ở trên chỉ dùng khi không có. */
const SERVER_DETAIL_CODES = new Set([
  "VALIDATION_FAILED", "RESOURCE_CONFLICT", "ACCOUNT_EXISTS", "NOTHING_TO_BILL", "PAYMENT_EXCEEDS_OUTSTANDING", "PLAN_LIMIT_REACHED", "LAST_OWNER_REQUIRED", "PASSWORD_LINK_INVALID",
]);

export function getFriendlyErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    const { detail, title } = error.problem ?? {};
    // detail trùng title nghĩa là máy chủ không có gì cụ thể hơn tên loại lỗi.
    if (SERVER_DETAIL_CODES.has(error.code) && detail && detail !== title) return detail;
    return FRIENDLY_MESSAGES[error.code] ?? error.problem?.detail ?? error.message ?? "Đã có lỗi xảy ra. Vui lòng thử lại.";
  }
  return "Đã có lỗi không mong muốn. Vui lòng thử lại.";
}
