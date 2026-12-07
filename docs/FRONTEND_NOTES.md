# TASK-013 — Frontend Notes

Ngày: 2026-12-06  
Nhánh/worktree: `feature/TASK-013-nextjs-shell` tại `D:\classOS-fe`

## Phạm vi đã triển khai

- Một ứng dụng Next.js App Router trong `frontend/`, gồm route group `(public)`, `(auth)`, `(platform)`, `(management)`, `(learning)`.
- Login bằng email/số điện thoại; cookie phiên HttpOnly do backend quản lý; không lưu token trong `localStorage`.
- API client cùng origin, tự gọi `GET /api/v1/auth/csrf` trước mỗi request ghi và gửi cookie `XSRF-TOKEN` qua header `X-XSRF-TOKEN`.
- Problem Details được ánh xạ thành `ApiError`; thông báo tiếng Việt và `traceId` được hiển thị khi có.
- Guard frontend chỉ phục vụ UX. Backend vẫn là ranh giới bảo mật cho session, membership, permission và data scope.
- Platform tenant list/detail/create/status/retry dùng đúng hợp đồng trong `TenantAdminController` và `TenantAdminIT`.
- Management/Learning chỉ là shell và placeholder, không tự bịa API hay nghiệp vụ chưa có.
- Tổ chức đang chọn được lưu trong `sessionStorage` dưới dạng tenant id/slug (không phải credential); API nghiệp vụ sau này vẫn phải mang `tenantId` trong path và được backend kiểm tra.

## Giả định và giới hạn

- Node baseline của frontend là `>=22.12.0`; máy hiện tại có Node 24.
- `CLASSOS_BACKEND_URL` chỉ được Next.js đọc phía server để rewrite `/api/*`; không đặt URL backend trong bundle public.
- Login nhận cùng một phản hồi `INVALID_CREDENTIALS` cho sai mật khẩu, tài khoản vô hiệu và khóa tạm theo ADR-013. UI không cố đoán nguyên nhân, chỉ đưa thông báo chung có nhắc thử lại sau 15 phút.
- Learning Portal chưa có endpoint nhận diện actor/relationship, nên tài khoản không có membership và không có platform permission tạm được đưa tới `/learning` sau khi probe platform bị 403. Đây là fallback UX, không cấp quyền.

## Yêu cầu backend

### 1. Bổ sung quyền platform vào `/api/v1/auth/me`

Hiện `UserResponse` chỉ có `id`, `displayName`, `email`, `phone`. Frontend cần permission để điều hướng đúng và chỉ hiển thị nút quản trị theo yêu cầu TASK-013.

Endpoint mong muốn: `GET /api/v1/auth/me`

```json
{
  "id": "00000000-0000-4000-8000-000000000001",
  "displayName": "Quản trị viên mẫu",
  "email": "admin@example.test",
  "phone": null,
  "platformRoles": ["PLATFORM_ADMIN"],
  "platformPermissions": ["platform.tenant.read", "platform.tenant.manage"]
}
```

- Hai mảng rỗng với tài khoản không có quyền platform.
- Chỉ là dữ liệu hỗ trợ UX; mọi endpoint vẫn bắt buộc `@RequirePlatformPermission`.
- Không trả permission tenant ở đây vì `/api/v1/auth/memberships` đã trả theo từng membership.

### 2. Chốt hợp đồng nhận diện Learning Portal

Frontend cần một dấu hiệu có thẩm quyền để biết tài khoản có quyền vào Learning Portal, thay vì suy đoán từ việc “không có membership”. Có thể mở rộng `/auth/me` bằng `availablePortals`, ví dụ:

```json
{
  "availablePortals": ["LEARNING"]
}
```

Hoặc cung cấp endpoint Learning theo ADR/Q15 sau khi Product Owner duyệt. Không yêu cầu triển khai nghiệp vụ Learning trong TASK-013.

## Verification

Chờ cập nhật sau khi chạy `pnpm lint`, `pnpm typecheck`, `pnpm test`, `pnpm build`. Chưa tuyên bố tích hợp backend pass nếu chưa chạy backend thật.

## Cập nhật 2026-12-06 — Tên miền con theo cổng (ADR-020)
- `src/lib/portal.ts` (host → cổng), `src/proxy.ts` (chuyển hướng theo host), `resolveLandingPath(user, memberships, portal)` chỉ nhận đúng loại tài khoản của cổng, `PORTAL_ACCESS_DENIED` + thu hồi phiên vừa tạo khi sai cổng, `OrganizationPicker` chỉ liệt kê tổ chức có vai trò nhân viên (không phải chỉ GUARDIAN), `allowedDevOrigins: ["*.localhost"]`.
- Đăng nhập thử local: `http://admin.localhost:3000`, `http://center.localhost:3000`, `http://parent.localhost:3000`.
- Đã sửa: lockfile hỏng do pnpm 12 (sinh lại bằng pnpm 10.28.2), ESLint quét thư mục cache, 2 lỗi typecheck test, test không cleanup DOM, 2 lỗi `set-state-in-effect`.
- Verification (2026-12-06): `pnpm typecheck`, `pnpm lint`, `pnpm test` (5 file, 14 test) đều đạt. Chưa chạy `pnpm build`.
