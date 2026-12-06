-- Review độc lập TASK-012/014: role TEACHER có data scope ASSIGNED_CLASSES (ADR-010, ADR-014) nhưng API danh sách giáo viên
-- chưa lọc theo lớp được phân công và trả điện thoại/email của mọi giáo viên. Rút quyền teacher.read khỏi TEACHER cho tới khi có
-- phân công lớp (TASK-016) để lọc đúng phạm vi. Thu hẹp quyền (an toàn); MANAGER/OWNER không đổi. Test RbacMatrixIT khóa ma trận mới.
DELETE FROM platform.role_permissions
WHERE role_code = 'TEACHER' AND permission_code = 'teacher.read' AND scope = 'TENANT';
