-- TASK-026: xuất dữ liệu cá nhân của một học viên theo yêu cầu gom cả hồ sơ, người giám hộ, điểm danh và tài chính: chỉ OWNER.
-- Test RbacMatrixIT khóa ma trận mới.
INSERT INTO platform.permissions (code, scope) VALUES ('data.export', 'TENANT');

INSERT INTO platform.role_permissions (role_code, permission_code, scope) VALUES
    ('OWNER', 'data.export', 'TENANT');
