# 23 — Production Readiness Score

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

| Chỉ số | Giá trị |
|---|---|
| Verified Quality Score (chỉ tiêu chí đã xác minh) | **48/100** |
| Verification Coverage | **88%** (64/73 tiêu chí) |
| Conservative Readiness Score | **40/100** → mức MVP |
| Critical blocker | 0 |
| High risk | 12 |
| Feature completeness (trung bình ma trận) | 63% |
| Nợ kỹ thuật | Chủ yếu ở frontend, vận hành, tài liệu (19_TECHNICAL_DEBT_REGISTER) |

Cách tính: PASS=1, PARTIAL=0.5, FAIL=0; điểm mỗi lĩnh vực nhân trọng số. Bản "Conservative" coi NOT_VERIFIED là chưa đạt. Việc chọn tiêu chí và xếp PASS/FAIL là đánh giá của người audit, không phải số đo; dùng để so sánh các đợt audit, không dùng như chứng nhận.

| Lĩnh vực | Trọng số | Verified | Đã xác minh | Conservative |
| --- | --- | --- | --- | --- |
| Product & Functional | 15 | 29% | 7/8 | 25% |
| UX/UI & Accessibility | 10 | 50% | 7/8 | 44% |
| Frontend | 8 | 43% | 7/7 | 43% |
| Backend & API | 10 | 79% | 7/7 | 79% |
| Database & Integrity | 10 | 63% | 4/6 | 42% |
| Security & Privacy | 15 | 50% | 8/10 | 40% |
| DevOps | 8 | 17% | 6/6 | 17% |
| QA | 8 | 30% | 5/5 | 30% |
| Performance | 5 | 100% | 2/5 | 40% |
| Observability | 5 | 25% | 4/4 | 25% |
| Maintainability | 4 | 63% | 4/4 | 63% |
| Documentation | 2 | 50% | 3/3 | 50% |

## Tiêu chí

### Product & Functional

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Điểm danh lưu đúng dữ liệu | FAIL | AUD-001 |
| Tính học phí đúng | PARTIAL | AUD-002, 003 |
| Ghi nhận thanh toán | PARTIAL | AUD-008 |
| Thông báo phụ huynh | FAIL | AUD-017 |
| Giáo viên/kế toán làm được việc của mình | FAIL | AUD-005 |
| Quản lý học viên và giám hộ | PARTIAL | AUD-006 |
| Onboarding tổ chức | PARTIAL | AUD-025 |
| Dữ liệu cổng phụ huynh đúng qua UI thật | NOT_VERIFIED | — |

### UX/UI & Accessibility

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Không tràn 375–1920px (26 màn, API giả lập) | PASS | Playwright |
| Không tràn ở 320px | PARTIAL | AUD-033 |
| Control có tên truy cập, một h1 mỗi màn | PASS | Playwright |
| Tương phản chữ (đo tự động, bỏ qua nền không đặc) | PASS | Playwright |
| Thông báo lỗi giúp sửa | FAIL | AUD-014 |
| Thao tác không làm mất việc đang làm | FAIL | AUD-001, 029 |
| UI theo quyền | FAIL | AUD-005, 029 |
| Bàn phím và screen reader thủ công | NOT_VERIFIED | — |

### Frontend

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| lint, typecheck, test, build | PASS | 13_QA |
| Không any/ts-ignore/dữ liệu giả trong mã chạy | PASS | grep |
| Quản lý state chưa lưu | FAIL | AUD-001 |
| Phân trang | FAIL | AUD-018 |
| Test luồng lõi | FAIL | AUD-013 |
| Dễ bảo trì | PARTIAL | AUD-028 |
| Khớp hợp đồng với backend thật | PARTIAL | smoke chỉ đọc |

### Backend & API

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Build + 575 test | PASS | mvnw verify |
| Phân quyền trên endpoint nghiệp vụ | PASS | AuthorizationCoverageIT |
| Validation và lỗi chuẩn | PASS | Problem Details |
| Bất biến nghiệp vụ | PARTIAL | AUD-002, 003 |
| Idempotency/đồng thời cho tiền | PASS | IT |
| Audit hành động nhạy cảm | PARTIAL | AUD-023 |
| Hợp đồng API máy đọc được | PARTIAL | không có OpenAPI |

### Database & Integrity

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Ràng buộc/trigger tài chính | PASS | migrations |
| Chống ghi danh chồng kỳ | FAIL | AUD-002 |
| Migration có version, role tách | PASS | Flyway |
| Rollout migration nhiều tenant | PARTIAL | AUD-022 |
| Khôi phục dữ liệu | NOT_VERIFIED | AUD-009 |
| Hiệu năng truy vấn dữ liệu lớn | NOT_VERIFIED | — |

### Security & Privacy

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Phiên, CSRF, băm mật khẩu, MFA | PASS | AuthIT, MfaIT |
| Cách ly tenant | PASS | TASK-012 IT |
| Không secret trong repo/history (quét theo mẫu) | PASS | git grep |
| Vòng đời tài khoản | FAIL | AUD-007 |
| Rate limiting | PARTIAL | AUD-015 |
| Không lộ dữ liệu tài khoản chéo tổ chức | FAIL | AUD-016 |
| Security headers/HTTPS | PARTIAL | AUD-026, 010 |
| Quyền chủ thể dữ liệu, retention | FAIL | AUD-012 |
| Quét dependency | NOT_VERIFIED | AUD-036 |
| Pentest | NOT_VERIFIED | — |

### DevOps

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Dựng lại môi trường dev (compose, wrapper, lockfile) | PASS | repo |
| Remote/sao lưu mã nguồn | FAIL | AUD-004 |
| CI | FAIL | AUD-010 |
| Deploy và rollback | FAIL | AUD-010 |
| Quản lý secret production | FAIL | AUD-010 |
| Disaster recovery | FAIL | AUD-009 |

### QA

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Unit + integration backend | PASS | 207 + 368 |
| Unit/component frontend | PARTIAL | 62 test |
| E2E qua UI | FAIL | AUD-013 |
| Đo coverage | FAIL | AUD-013 |
| Cổng tự động chặn merge | FAIL | AUD-010 |

### Performance

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Phân trang phía server | PASS | Paging |
| Giới hạn pool và statement timeout | PASS | 15s |
| Load test | NOT_VERIFIED | — |
| Kế hoạch truy vấn/index | NOT_VERIFIED | — |
| Web Vitals/bundle | NOT_VERIFIED | — |

### Observability

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| traceId và health | PASS | TraceIdFilter |
| Log có cấu trúc/tập trung | FAIL | AUD-011 |
| Metrics và cảnh báo | FAIL | AUD-011 |
| Ghi sự kiện đăng nhập | FAIL | AUD-023 |

### Maintainability

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Ranh giới module được test | PASS | ArchitectureTest |
| Chất lượng backend | PASS | đọc mã |
| Khả năng đọc frontend | FAIL | AUD-028 |
| Không mã chết | PARTIAL | AUD-034 |

### Documentation

| Tiêu chí | Kết quả | Bằng chứng |
| --- | --- | --- |
| Quyết định/ADR | PASS | DECISIONS.md |
| README/tiến độ đúng | FAIL | AUD-027 |
| Runbook | PARTIAL | AUD-027 |

## Release gates

| Gate | Kết quả |
| --- | --- |
| Không còn critical blocker mở | Đạt (0 CRITICAL) |
| Không có rủi ro mất dữ liệu nghiêm trọng | KHÔNG đạt: AUD-001, AUD-004, AUD-009 |
| Authn/authz đã xác minh | Đạt ở backend (test); UI theo vai trò lỗi (AUD-005) |
| Luồng trọng yếu được kiểm thử | KHÔNG đạt qua UI (AUD-013) |
| Build bắt buộc không lỗi | Đạt |
| Backup/recovery đã xác minh | KHÔNG đạt (AUD-009) |
| Có deploy/rollback an toàn | KHÔNG đạt (AUD-010) |
| P0 đủ bằng chứng | Đạt |
| High risk được chấp nhận | KHÔNG đạt (chưa có chấp nhận nào) |

Kết luận: không đủ điều kiện PRODUCTION-READY.
