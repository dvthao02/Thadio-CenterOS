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
- Tổ chức đang chọn được lưu trong `sessionStorage` chỉ dưới dạng tenant id (không phải credential); API nghiệp vụ vẫn mang `tenantId` trong path và được backend kiểm tra.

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

## Cập nhật 2026-12-07 — Learning Portal, học viên và nhập CSV

### Đã triển khai

- Learning Portal mobile-first tại `/learning`: chỉ chọn membership có role `GUARDIAN`, danh sách “Con của tôi”, lịch học theo khoảng ngày (mặc định 30 ngày tới), hiển thị buổi hủy và lý do, tổng hợp/danh sách chuyên cần, hóa đơn có dòng phí/điều chỉnh/trạng thái thanh toán/số còn phải thu, và phiếu thu kèm phân bổ.
- Tiền VND được định dạng trực tiếp từ chuỗi số nguyên qua `formatVndAmount`; không chuyển sang `number`/số thực để tính toán.
- Đổi mật khẩu tại `/learning/change-password`; xác nhận hai lần ở client, gọi `POST /auth/change-password`, hiển thị lỗi 400/Problem Details và thông báo các phiên khác bị thu hồi sau khi thành công.
- Management Portal tại `/manage/students`: tìm kiếm, phân trang, lọc `ACTIVE|ARCHIVED`, tạo, sửa, lưu trữ và khôi phục học viên.
- Chi tiết học viên: xem người giám hộ, tìm và liên kết hồ sơ có sẵn, gỡ liên kết, đặt người chính; xem trạng thái tài khoản Learning, cấp tài khoản bằng identifier/mật khẩu khởi tạo khi cần, và thu hồi tài khoản.
- Nhập CSV tại `/manage/students/import`: tải tệp mẫu, đọc bằng `await file.text()`, gửi thân `text/csv` (không multipart), preview từng dòng `OK|DUPLICATE|ERROR`, tổng kết/cột bỏ qua, bắt buộc preview trước khi nhập, và chỉ cho bỏ qua dòng lỗi sau cảnh báo/xác nhận rõ.
- `api-client` hỗ trợ thân văn bản và tải Blob nhưng vẫn dùng cookie cùng origin, CSRF cho request ghi và ánh xạ Problem Details như luồng JSON.
- Chỉ lưu `classos.selectedTenantId` trong `sessionStorage`; dữ liệu tài khoản, học viên và token không được lưu tại client storage.

### File thay đổi chính

- Nền tảng chung: `src/lib/api-client.ts`, `src/lib/api-error.ts`, `src/lib/selected-organization.ts`, `src/lib/utils.ts`; type/service mới trong `src/types/learning.ts`, `src/types/student.ts`, `src/services/learning-service.ts`, `src/services/student-service.ts` và cập nhật `src/services/auth-service.ts`.
- Learning: route/layout dưới `src/app/(learning)/learning/`, `src/features/learning/learning-portal.tsx`, `learning-child-panels.tsx`, `src/features/auth/change-password-form.tsx`.
- Management: route dưới `src/app/(management)/manage/students/`, `src/features/management/students/student-list.tsx`, `create-student-form.tsx`, `student-detail.tsx`, `student-import.tsx`; cập nhật menu Management.
- Test mới/cập nhật cho API CSV, định dạng tiền, Learning selection/service, đổi mật khẩu, student service và luồng preview/import.

### Giới hạn và backend

- Chưa chạy kiểm thử tích hợp qua trình duyệt với ba tài khoản demo trong phiên này; dev server của Product Owner được giữ nguyên theo ràng buộc.
- Không phát hiện hợp đồng frontend nào còn thiếu trong `docs/API_CONTRACT.md` cho phạm vi này; chưa yêu cầu backend bổ sung.
- Không thêm dependency. Không chạy `pnpm build`, `pnpm dev`, `pnpm install`; không xóa `.next`.

### Verification thực tế (2026-12-07)

- `pnpm typecheck`: đạt.
- `pnpm lint`: đạt sau khi sửa một lỗi `react-hooks/set-state-in-effect` ở loading state Learning Portal.
- `pnpm test`: đạt 11 test files, 23 tests. Vitest có cảnh báo cấu hình Vite ESM/CJS mang tính chuẩn bị cho phiên bản tương lai, không làm test thất bại.

## Cập nhật 2026-12-07 — Điểm danh, học phí, VietQR và dashboard

### Đã triển khai

- Lớp học: danh sách/tìm/lọc/tạo lớp; chi tiết lớp có trạng thái, giáo viên được phân công, ghi danh/kết thúc ghi danh, gán chính sách học phí, lịch buổi học, tạo và hủy buổi có lý do.
- Điểm danh mobile-first: bảng học viên với bốn nút trạng thái lớn, ghi chú, tiến độ, lưu tạm, chỉ cho chốt khi đủ, hiển thị lỗi 409; buổi đã chốt chỉ hiện chức năng điều chỉnh và lý do với membership có `attendance.adjust`, lỗi 403 vẫn do backend quyết định và được hiển thị thân thiện.
- Điểm danh QR: thẻ QR trong chi tiết học viên, in bằng CSS `@media print`, đổi mã có xác nhận; màn quét dùng `BarcodeDetector` + `getUserMedia`, không thêm dependency, fallback nhập mã thủ công, chặn cùng mã liên tiếp trong 3 giây, hiển thị `alreadyMarked` và tiến độ từ backend.
- Học phí: chính sách học phí, gán cho ghi danh; danh sách hóa đơn lọc kỳ/trạng thái/thanh toán, tạo nháp hàng loạt, chi tiết dòng phí/cảnh báo tính lại, phát hành có xác nhận cảnh báo, điều chỉnh và hủy.
- Phiếu thu: ghi nhận tiền mặt/chuyển khoản, tự phân bổ hoặc chọn hóa đơn, hủy có lý do. `Idempotency-Key` sinh bằng `crypto.randomUUID()` cho một nội dung khoản thu và được giữ nguyên khi thử lại sau lỗi; đổi nội dung sẽ sinh khóa mới.
- Tiền VND tiếp tục là chuỗi số nguyên ở mọi type/form/service; frontend không dùng số thực JavaScript để tính học phí, công nợ hay phân bổ.
- Báo cáo công nợ: tổng hợp, bảng chi tiết và tải CSV qua API client có cookie.
- VietQR: cài đặt tài khoản ngân hàng với danh sách BIN phổ biến có cảnh báo cần đối chiếu NAPAS; chỉ membership có `settings.manage` thấy nút lưu. Chi tiết hóa đơn Management và hóa đơn Learning còn nợ có QR, thông tin chuyển khoản, số tiền và nhắc mở lại sau khi thu thêm; 409 được diễn giải thân thiện.
- Dashboard `/manage`: học viên ACTIVE, lớp ACTIVE, buổi hôm nay và tổng còn phải thu; từng API 403 được ẩn độc lập. Menu Management lọc theo permission đã biết từ membership.
- Không thêm dependency, không lưu token/PII trong browser storage, không thay đổi proxy hay hợp đồng tên miền con.

### File thay đổi chính

- Type/service: `frontend/src/types/management.ts`, `student.ts`, `learning.ts`; `frontend/src/services/class-service.ts`, `finance-service.ts`, `settings-service.ts`, cùng phần mở rộng student/learning service.
- Feature: `frontend/src/features/management/{classes,attendance,finance,settings}`, `dashboard.tsx`, `management-shell.tsx`, thẻ QR học viên; mở rộng `frontend/src/features/learning/learning-child-panels.tsx`.
- Route: trang thật dưới `frontend/src/app/(management)/manage/` cho classes, attendance, tuition, invoices, payments, reports/receivables và settings/bank-account; dashboard và layout Management được cập nhật.
- Nền tảng/test: `frontend/src/hooks/use-selected-membership.ts`, `frontend/src/lib/{api-error,utils}.ts`, CSS in thẻ; test service tài chính/lớp và logic quét QR thuần.

### Việc còn lại và phối hợp backend

- Chưa chạy kiểm thử tích hợp trình duyệt với backend thật hoặc ba tài khoản demo; phiên này chỉ kiểm thử mock và giữ nguyên dev server dùng chung theo yêu cầu.
- Chưa phát hiện endpoint/trường/mã lỗi nào cần backend bổ sung so với `docs/API_CONTRACT.md`.
- Cần Product Owner/QA thử camera trên Chrome Android thật, quyền camera HTTPS/localhost, in thẻ và luồng VietQR với ứng dụng ngân hàng trước pilot.
- Cảnh báo Vitest/Vite về `vitest.config.ts` dùng ESM trong file đang được nạp CommonJS vẫn còn; đây là cảnh báo chuẩn bị cho major tương lai, không làm test thất bại. Không đổi cấu hình/package trong phạm vi này.

### Verification thực tế (lần chạy cuối, 2026-12-07)

- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm typecheck`: đạt, `tsc --noEmit` exit code 0.
- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm lint`: đạt, ESLint `--max-warnings=0` exit code 0.
- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm test`: đạt 14 test files, 30 tests, exit code 0.
- Lần chạy test trung gian đã thất bại do dữ liệu thời gian của test chống quét lặp đặt 2 giây nhưng kỳ vọng qua cửa sổ 3 giây: `AssertionError: expected false to be true // Object.is equality`; `Test Files 1 failed | 13 passed (14)`, `Tests 1 failed | 29 passed (30)`. Đã sửa mốc giả lập thành 3,1 giây và chạy lại toàn bộ đạt như trên.
- Không chạy `pnpm build`, `pnpm dev`, `pnpm install`; không xóa `.next`; không thực hiện thao tác Git thay đổi trạng thái.

## Cập nhật 2026-12-07 — Gói dịch vụ, hạn mức và học phí trọn khóa/combo

### Đã triển khai

- Platform Admin: trang chi tiết tổ chức có khối Thuê bao, hiển thị gói hiệu lực, trạng thái tiếng Việt, ngày hết hạn, số ngày còn lại (tính cả ngày hết hạn), hạn mức học viên và lịch sử. Form kích hoạt/đổi gói đọc danh sách gói từ API, giữ giá dưới dạng chuỗi VND, kiểm tra dùng thử tối đa 90 ngày và xác nhận rõ tác động hạn mức trước khi gửi. Có thao tác ngừng thuê bao với xác nhận; lỗi 400/404/409 có diễn giải thân thiện.
- Management: banner gói dịch vụ đặt trong layout dùng chung, cảnh báo dùng thử còn tối đa 7 ngày, thông báo gói hết hạn và hiện thanh X/Y học viên; gói không giới hạn không hiện thanh. API trả 403 được ẩn hoàn toàn, không báo lỗi cho người không có quyền.
- Hạn mức: thêm mới, khôi phục và nhập CSV đều nhận diện `PLAN_LIMIT_REACHED` và hiện khối riêng “Đã đạt giới hạn gói”, hướng dẫn lưu trữ bớt học viên hoặc liên hệ nâng cấp, thay cho lỗi chung.
- Học phí: type/service/form hỗ trợ `COURSE` (Trọn khóa) và `PACKAGE` (Gói/combo); chỉ `PACKAGE` bắt buộc/gửi `sessionsCount` từ 1–500. Danh sách chính sách và bộ chọn khi gán vào ghi danh hiện nhãn loại và số buổi.
- Hóa đơn: thêm nhãn tiếng Việt cho `COURSE_FEE`, `PACKAGE_FEE`; cảnh báo `PACKAGE_SESSIONS_EXCEEDED` giải thích rõ hệ thống không tự tính thêm tiền và cần gán gói mới nếu cần.
- Không thêm dependency; không lưu token/PII trong browser storage; không thay đổi proxy hay hợp đồng tên miền con.

### File thay đổi chính

- Type/service/lỗi: `frontend/src/types/{tenant,management}.ts`, `frontend/src/services/{tenant-service,finance-service}.ts`, `frontend/src/lib/api-error.ts`.
- Platform: `frontend/src/features/platform/{tenant-detail-view,subscription-panel,subscription-presenter}.tsx` (presenter dùng `.ts`) và test liên quan.
- Management subscription: `frontend/src/features/management/subscription/{subscription-banner,plan-limit-notice}.tsx` và test; cập nhật `management-shell.tsx` cùng ba luồng học viên tạo/khôi phục/nhập CSV.
- Finance: `frontend/src/features/management/finance/{fee-policies,invoice-detail,finance-presenter}.*`, cập nhật bộ chọn chính sách trong `classes/class-detail.tsx`, cùng test form/presenter.
- Test service mới: `frontend/src/services/tenant-service.test.ts`.

### Việc còn lại và phối hợp backend

- Không thêm cột/nhãn thuê bao vào danh sách tổ chức: `GET /api/v1/platform/tenants` hiện không trả `subscriptionState`/gói hiệu lực; gọi endpoint chi tiết cho từng dòng sẽ tạo N request. Nếu cần cột này, backend nên bổ sung các trường tóm tắt vào response danh sách trong một truy vấn.
- Không có endpoint hoặc mã lỗi bắt buộc nào còn thiếu cho phạm vi đã làm. Chưa chạy tích hợp trình duyệt với backend thật; cần QA thử luồng đổi/ngừng gói và hạn mức bằng tài khoản platform/OWNER/MANAGER trước pilot.
- Cảnh báo Vitest/Vite về `vitest.config.ts` dùng ESM trong file được nạp CommonJS vẫn còn và không làm test thất bại; không đổi package/config ngoài phạm vi.

### Verification thực tế (lần chạy cuối, 2026-12-07)

- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm typecheck`: đạt, `tsc --noEmit` exit code 0.
- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm lint`: đạt, ESLint `--max-warnings=0` exit code 0.
- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm test`: đạt 21 test files, 44 tests, exit code 0.
- Lần chạy `typecheck` trung gian thất bại với `error TS18047: 'subscription.studentLimit' is possibly 'null'.` tại hai vị trí trong `subscription-banner.tsx`; đã thu hẹp kiểu trực tiếp và chạy lại đạt.
- Lần chạy test trung gian thất bại `Test Files 1 failed | 20 passed (21)`, `Tests 1 failed | 43 passed (44)` với `TestingLibraryElementError: Unable to find an element with the text: /499\.000 ₫\/tháng/`. Test phát hiện state `<select>` giữ mã `FREE` không có trong danh sách lựa chọn; đã sửa fallback sang gói hợp lệ đầu tiên và chạy lại toàn bộ đạt như trên.
- Không chạy `pnpm build`, `pnpm dev`, `pnpm install`; không xóa `.next`; không thực hiện thao tác Git thay đổi trạng thái.

## Cập nhật 2026-12-07 — Xác thực hai lớp TOTP (TASK-026 frontend)

### Đã triển khai

- Login dùng chung cho ba cổng hỗ trợ hai bước: khi nhận `MFA_REQUIRED`, giữ `identifier` và `password` trong React state, khóa hai trường cũ và hiện ô “Mã xác thực” hỗ trợ TOTP hoặc mã khôi phục. `INVALID_MFA_CODE` hiển thị tại trường mã; nút “Quay lại” trở về bước thông tin đăng nhập mà không xóa mật khẩu.
- Thêm trang dùng chung `/account/security`, nằm ngoài route riêng của từng portal nên hoạt động tự nhiên trên `admin.`, `center.` và `parent.`. `PortalShell` dùng chung đặt link “Bảo mật tài khoản” cho cả ba shell; trang vẫn được bọc `PortalGuard`.
- Trang bảo mật tải trạng thái MFA, enroll và confirm TOTP, hiển thị QR qua `next/image` bằng `data:image/svg+xml` chỉ khi chuỗi backend bắt đầu đúng bằng `<svg`, hiển thị bí mật base32 theo nhóm bốn ký tự và có sao chép.
- Sau confirm, tám mã khôi phục chỉ nằm trong state của trang, có sao chép tất cả và tải `.txt` bằng `Blob`; nút đóng bị khóa đến khi người dùng xác nhận đã lưu. Mã được xóa khỏi state khi đóng và toàn bộ state bị hủy khi rời trang; không dùng localStorage/sessionStorage.
- Luồng tắt MFA yêu cầu mật khẩu `type=password`, mã TOTP/mã khôi phục và checkbox xác nhận. Phản hồi 400 hiện lỗi riêng tại mật khẩu; 401 `INVALID_MFA_CODE` hiện lỗi riêng tại mã. Thành công xóa các trường nhạy cảm khỏi state.
- API client dùng chung nhận diện mọi request `/api/v1/platform/**` bị 403 `MFA_ENROLLMENT_REQUIRED`, phát sự kiện cho root redirector chuyển tới `/account/security?reason=platform-mfa`; trang hiển thị thông báo bắt buộc MFA. Bổ sung thông báo tiếng Việt cho `MFA_REQUIRED`, `INVALID_MFA_CODE`, `MFA_ENROLLMENT_REQUIRED`.
- Không log hoặc lưu storage mật khẩu, TOTP, bí mật enroll hay mã khôi phục. Không thêm dependency.

### File thay đổi chính

- Auth/type/service: `frontend/src/types/auth.ts`, `frontend/src/services/auth-service.ts`, `frontend/src/features/auth/login-form.tsx`, `frontend/src/features/auth/account-security.tsx` và test tương ứng.
- Route/shell: `frontend/src/app/(account)/account/security/page.tsx`, `frontend/src/components/portal-shell.tsx`.
- Xử lý bắt buộc MFA platform: `frontend/src/lib/api-client.ts`, `frontend/src/lib/api-error.ts`, `frontend/src/components/platform-mfa-redirect.tsx`, `frontend/src/app/layout.tsx` và test tương ứng.

### Việc còn lại và phối hợp backend

- Không phát hiện endpoint, trường hoặc mã lỗi nào cần backend bổ sung so với mục TASK-026 trong `docs/API_CONTRACT.md`.
- Chưa chạy tích hợp trình duyệt với backend thật theo ràng buộc giữ nguyên dev server. Cần QA bằng ứng dụng Authenticator thật cho ba cổng: quét QR, thử lệch thời gian/mã dùng lại, dùng một mã khôi phục để login hoặc tắt MFA, tải tệp và xác nhận tài khoản platform bị chuyển hướng khi cấu hình bắt buộc MFA bật.
- Đường dẫn `/account/security` là lựa chọn frontend đã chốt cho màn hình dùng chung ba host; không cần thay đổi proxy vì đường dẫn này không thuộc portal khác.

### Verification thực tế (lần chạy cuối, 2026-12-07)

- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm typecheck`: đạt, `tsc --noEmit`, exit code 0.
- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm lint`: đạt, ESLint `--max-warnings=0`, exit code 0.
- `COREPACK_HOME=D:\classOS\frontend\.corepack; corepack pnpm test`: đạt 23 test files, 55 tests, exit code 0. Cảnh báo Vite ESM/CJS đã có từ trước vẫn xuất hiện và không làm test thất bại.
- Lần chạy lint trung gian thất bại với `react-hooks/set-state-in-effect` tại `account-security.tsx:64:10` và một warning `@next/next/no-img-element`; đã đổi tải trạng thái ban đầu sang callback bất đồng bộ trong effect, dùng `next/image`, rồi chạy lại toàn bộ đạt như trên.
- Không chạy `pnpm build`, `pnpm dev`, `pnpm install`; không xóa `.next`; không thực hiện thao tác Git thay đổi trạng thái.

## Cập nhật 2026-12-07 — Nhân sự và báo cáo thu tiền/chuyên cần (Claude hoàn thiện, Codex hết hạn mức)

- Codex job 5 dừng giữa chừng vì hết hạn mức sử dụng (mở lại 16:01); phần Codex để lại: `services/staff-service.ts`, `services/report-service.ts`, `types/staff.ts`, hai presenter. Claude viết phần giao diện còn lại để không chặn pilot.
- Mới: `/manage/staff` (`features/management/staff/staff-screen.tsx`): danh sách thành viên (ẩn role GUARDIAN vì quản lý ở trang học viên), đổi vai trò, thu hồi, gắn hồ sơ giáo viên, thêm nhân sự (tự tạo tài khoản khi gửi mật khẩu khởi tạo, hoặc tạo luôn hồ sơ giáo viên), CRUD hồ sơ giáo viên. Menu "Nhân sự" hiện với `membership.manage`.
- Mới: `/manage/reports/collections` và `/manage/reports/attendance` (`features/management/reports/activity-reports.tsx`) có chọn khoảng ngày, kiểm tra ≤ 366 ngày, tải CSV. Báo cáo chuyên cần chỉ hiện 100 dòng đầu (CSV có đủ). Chưa có bộ lọc theo lớp/học viên (service đã hỗ trợ `classId`, `studentId`).
- Thêm thông báo cho `RATE_LIMITED` (429) và `LAST_OWNER_REQUIRED`.
- Kiểm tra thật: `typecheck`, `lint` đạt; `test` 25 file / 62 test đạt; `pnpm build` đạt (28 route gồm 3 trang mới). QA Chromium với API dev: tạo giáo viên + tài khoản qua form (liên kết hồ sơ đúng), báo cáo thu tiền và chuyên cần ra số liệu thật, tải CSV, báo lỗi khoảng > 366 ngày, không tràn ngang ở 375px. Dữ liệu QA đã được xóa.

## Cập nhật 2026-12-08 — Đồng bộ giao diện theo iOrder CMS

- Nguồn tham chiếu (chỉ đọc): `D:\project-website-iorder\website-iorder\apps\admin\src\styles\` và `components/admin/admin-shell.tsx`. Lấy bảng màu theo giao diện CMS đang dùng (xanh thông, vàng kim, nền kem), không lấy trang trí theo mùa.
- Hệ thống style mới trong `frontend/src/styles/`: `tokens.css` (biến `--ui-*`, đổi theme chỉ sửa file này), `base.css`, `components.css`, `shell.css`. Màn hình dùng tiện ích theo token (`text-muted`, `bg-surface`, `border-line`…), không dùng lại `slate-*`, `cyan-*`.
- Thành phần mới: `components/ui/{badge,page-header,icon}.tsx`, `components/current-user-context.ts`, `features/management/classes/classroom-presenter.ts`. `PortalShell` có sidebar nhóm menu, thu gọn được, ngăn kéo trên màn hẹp. Font Inter qua `next/font`. Không thêm dependency.
- Bảng trên điện thoại dùng `ui-table--stack` + `data-label` (lớp, hóa đơn, phiếu thu, nhân sự). Bảng báo cáo, lịch sử thuê bao và xem trước CSV vẫn cuộn ngang.
- Kiểm tra thật: `eslint --max-warnings=0`, `tsc --noEmit` đạt; Vitest 25 file / 62 test đạt; `next build` đạt. QA trình duyệt (Playwright) 26 màn ở 1440px và 390px, thêm menu tài khoản, sidebar thu gọn, ngăn kéo, trang con của phụ huynh: không tràn ngang trang, không lỗi JavaScript.
- CHƯA kiểm: QA này dùng API giả lập trong trình duyệt với dữ liệu giả, không chạy với backend thật (không có tài khoản thử). Chưa thử trạng thái lỗi/rỗng của mọi màn, trang in thẻ QR, điện thoại thật. Chỉnh sửa cuối cho căn lề nút "Đăng xuất" trong menu tài khoản chưa chụp lại.

## Cập nhật 2026-12-09 — Ngăn chồng lớp và nút biểu tượng

- Dùng sẵn trong `components/ui`: `Dialog` (`size="wide"` cho hồ sơ, `fullHref` cho trang riêng), `ActionLayer`, `DrawerLink`, `rowOpen` (`layers.tsx`), `IconButton`/`IconLink`, `Button icon`, `Pager`.
- `IconButton` luôn có `label` tiếng Việt (làm `aria-label` và chú thích khi rê chuột).
- Kiểm tra thật: `check.ps1 -SkipBackend` đạt (61 file / 162 test, lint, typecheck, build). Đã mở trên trình duyệt với API dev: lớp, ngăn học viên chồng trên ngăn lớp, hóa đơn, thu tiền từ công nợ, thêm nhân sự, học viên ở 390px, cổng phụ huynh, ngăn trung tâm ở Admin Portal.
- Chưa bấm thử trên trình duyệt: các thao tác ghi trong ngăn (thu tiền, phát hành, hủy), in phiếu thu và thẻ QR từ trong ngăn.

## Cập nhật 2026-12-09 — Thử trọn luồng với API dev

- Đã bấm thật: chính sách học phí, hồ sơ giáo viên, tạo và kích hoạt lớp, ghi danh, gán học phí, tạo và hủy buổi, điểm danh ở 390px, thu theo đợt, điều chỉnh hóa đơn, thu và hủy phiếu thu, xuất CSV công nợ, báo cáo, thêm học viên và người giám hộ, kết thúc ghi danh, kết thúc lớp, cổng phụ huynh ở 390px. Không có phản hồi API từ 400 trở lên.
- Đã sửa: hóa đơn thiếu dòng điều chỉnh; học viên đã nghỉ vẫn nằm trong danh sách đang ghi danh; lớp đã kết thúc còn nút ghi danh và tạo buổi; ngăn học phí không cho biết đang áp dụng gì; tạo lớp xong không mở lớp; ghi danh không báo đã xong; nút "Phát hành 0 nháp"; ô ngày thu và ô kỳ không có nhãn; số tiền bị xuống dòng trên điện thoại; thiếu biểu tượng tab (`app/icon.svg`).
- Chưa thử: in phiếu thu và thẻ QR, quét camera, nhập CSV, tài khoản vai giáo viên và kế toán, điện thoại thật.

## Cập nhật 2026-12-09 — Chuẩn hóa điều hướng và vận hành trung tâm

- Navigation Management Portal được gom theo công việc, đào tạo, học phí, báo cáo và cài đặt; chỉ hiện mục người dùng có quyền. Thêm trang Lịch học toàn trung tâm, Giáo viên riêng, hub Báo cáo và dùng tên trung tâm thay cho slug.
- Lịch học hỗ trợ tuần, lọc lớp/trạng thái, phân trang, tạo/sửa/hủy buổi và tạo lịch lặp; chống response cũ ghi đè khi đổi bộ lọc nhanh. Danh sách giáo viên có phân trang backend, lưu trữ/khôi phục và tách khỏi quản lý tài khoản/phân quyền.
- Shell mobile có focus trap, `inert`, khôi phục focus; panel lồng nhau che lớp dưới rõ hơn. Header gọn, banner gói chỉ hiện khi cần, thông báo hiển thị lần lượt; Report Hub tự kiểm tra `report.read`.
- Kiểm tra thật: frontend 70 file / 191 test, lint, typecheck và production build đều đạt; backend 215 unit + 458 integration test đạt khi bỏ bước repackage vì JAR dev đang được tiến trình khác sử dụng.

## Cập nhật 2026-12-09 — Sửa lớp, chính sách học phí và cấp lại mật khẩu

- `one-time-link.tsx` và `identity-fields.tsx` chuyển từ `features/platform` sang `components/` để cổng quản lý dùng chung.
- `components/password-reset-dialog.tsx`: người cấp nhập lại mật khẩu của mình rồi nhận link dùng một lần. `passwordLinkUrl(origin, token, recipient)` đổi sang tên miền con của người nhận.
- Nút "Cấp lại mật khẩu" ở Nhân sự (thành viên đang hoạt động, trừ chủ trung tâm) và ở tài khoản người giám hộ trong hồ sơ học viên. Điều kiện thật nằm ở backend.
