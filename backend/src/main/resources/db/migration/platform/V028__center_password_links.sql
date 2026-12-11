-- Trung tâm cấp lại mật khẩu cho thành viên. Link của trung tâm ghi cấp cho trung tâm nào, nhóm nào,
-- để lúc dùng link còn kiểm lại: tài khoản có thêm quyền ở nơi khác thì link mất hiệu lực.
ALTER TABLE platform.password_links
    ADD COLUMN tenant_id uuid,
    ADD COLUMN audience text,
    ADD CONSTRAINT fk_password_links_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    ADD CONSTRAINT ck_password_links_scope CHECK ((tenant_id IS NULL AND audience IS NULL)
        OR (tenant_id IS NOT NULL AND audience IS NOT NULL AND audience IN ('STAFF', 'GUARDIAN')));
