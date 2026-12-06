# ClassOS — Kế hoạch kiểm thử (khởi tạo ở TASK-012)

Nguồn: AGENTS.md §10. Chỉ ghi những gì **đã có test chạy thật**; mục chưa làm ghi rõ "chưa". Cập nhật mỗi task.

## Cổng cách ly tenant (TASK-012)

| ID | Kịch bản | Test chứng minh | Trạng thái |
|---|---|---|---|
| SEC-001 | Không đăng nhập không truy cập API riêng tư | `AuthIT`, `TenantAccessIT`, `TenantHttpContextIT` | Đã có |
| SEC-002 | User tenant A không đọc/sửa dữ liệu B dù biết UUID (kể cả dòng cùng UUID ở hai tenant) | `TenantAccessIT` (404 giống nhau cho người ngoài và tenant không tồn tại), `TenantHttpContextIT` (header/query giả vô tác dụng), `TenantProvisioningIT` (cách ly dữ liệu giữa tenant) | Đã có |
| SEC-003 | Pool size 1: A → B → A, rollback, exception không rò context | `TenantTransactionIT`, `TenantConcurrencyIT` (8 luồng × 60 vòng, pool 3) | Đã có |
| SEC-004 | Không có context hoặc tenant bị khóa: đóng cửa; job nền tự có context riêng | `TenantContextFailClosedIT`, `TenantHttpContextIT`, `TenantAccessIT` | Đã có |
| SEC-005 | Giáo viên không điểm danh lớp chưa phân công; phụ huynh không xem con người khác | — | Chưa (cần dữ liệu lớp/giám hộ: TASK-016/018/024) |
| SEC-006 | Platform admin không đọc dữ liệu học viên; role runtime không có DDL | `RbacMatrixIT`, `TenantAccessIT`, `TenantSchemaPrivilegesIT`, `TenantRoleAdversarialIT` | Đã có |
| DB-001 | Provision hai lần/đồng thời không tạo trùng | `TenantProvisioningIT` | Đã có |
| DB-002 | Migration lỗi ghi trạng thái, retry an toàn, tenant khác không đổi | `TenantProvisioningFailureIT` | Đã có |
| ISO-001 | Rủi ro đã biết: role tenant vượt schema được nếu SQL ghi tên schema | `TenantRoleAdversarialIT` (test ghi nhận rủi ro; biện pháp bù: ISO-002) | Đã có |
| ISO-002 | SQL mapper tenant không tự chọn schema, không đổi search_path/role, không DDL | `TenantMapperSqlGuardTest` | Đã có |

## Chưa làm (theo task)

EDU-001 (TASK-016/018), FIN-001/002 (TASK-020), FIN-003 (TASK-022), FIN-004 (TASK-021), OPS-001 (TASK-026). E2E: TASK-027.
