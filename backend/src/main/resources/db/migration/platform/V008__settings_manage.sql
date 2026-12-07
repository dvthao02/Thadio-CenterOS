-- TASK-030: đổi tài khoản ngân hàng nhận tiền của tổ chức là thao tác nhạy cảm (đổi sai/lừa đảo = tiền học phí chảy sai chỗ): chỉ OWNER.
-- MANAGER và ACCOUNTANT chỉ xem (payment.read) và dùng mã QR. Test RbacMatrixIT khóa ma trận mới.
INSERT INTO platform.permissions (code, scope) VALUES ('settings.manage', 'TENANT');

INSERT INTO platform.role_permissions (role_code, permission_code, scope) VALUES
    ('OWNER', 'settings.manage', 'TENANT');
