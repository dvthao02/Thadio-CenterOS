-- PA-04: quản trị platform khóa và mở tài khoản. Chỉ cấp sửa đúng cột trạng thái; email, số điện thoại, tên vẫn bất biến.
GRANT UPDATE (status, updated_at, version) ON platform.users TO classos_platform;
