-- TASK-018: điều chỉnh điểm danh SAU KHI chốt buổi là thao tác riêng (AGENTS.md §5.3 bước 6): cần quyền, lý do và audit.
-- Chỉ OWNER và MANAGER; TEACHER chỉ điểm danh khi buổi còn mở. Test RbacMatrixIT khóa ma trận mới.
INSERT INTO platform.permissions (code, scope) VALUES ('attendance.adjust', 'TENANT');

INSERT INTO platform.role_permissions (role_code, permission_code, scope) VALUES
    ('OWNER',   'attendance.adjust', 'TENANT'),
    ('MANAGER', 'attendance.adjust', 'TENANT');
