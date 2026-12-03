-- Membership, role, permission (TASK-008, ADR-010, ADR-014).
-- Chạy bằng role classos_migration. Role runtime chỉ ĐỌC roles/permissions/role_permissions:
-- muốn đổi ma trận quyền phải qua migration có review (và sửa test khóa ma trận).

CREATE TABLE platform.roles (
    code        text    NOT NULL,
    -- Role platform và role tenant không lẫn nhau (AGENTS.md §5.1).
    scope       text    NOT NULL,
    -- Phạm vi dữ liệu mặc định của role; module nghiệp vụ dùng để lọc (TASK-014 trở đi).
    data_scope  text    NOT NULL,
    is_system   boolean NOT NULL DEFAULT true,

    CONSTRAINT pk_roles PRIMARY KEY (code),
    CONSTRAINT uq_roles_code_scope UNIQUE (code, scope),
    CONSTRAINT ck_roles_scope CHECK (scope IN ('TENANT', 'PLATFORM')),
    CONSTRAINT ck_roles_data_scope CHECK (data_scope IN ('ORGANIZATION', 'ASSIGNED_CLASSES', 'LINKED_CHILDREN', 'NONE')),
    CONSTRAINT ck_roles_platform_has_no_data_scope CHECK ((scope = 'PLATFORM') = (data_scope = 'NONE'))
);

CREATE TABLE platform.permissions (
    code  text NOT NULL,
    scope text NOT NULL,

    CONSTRAINT pk_permissions PRIMARY KEY (code),
    CONSTRAINT uq_permissions_code_scope UNIQUE (code, scope),
    CONSTRAINT ck_permissions_scope CHECK (scope IN ('TENANT', 'PLATFORM')),
    CONSTRAINT ck_permissions_code_format CHECK (code ~ '^[a-z]+(\.[a-z]+)+$')
);

CREATE TABLE platform.role_permissions (
    role_code       text NOT NULL,
    permission_code text NOT NULL,
    scope           text NOT NULL,

    CONSTRAINT pk_role_permissions PRIMARY KEY (role_code, permission_code),
    -- Khóa ngoại kép: role và permission phải cùng scope, nên role tenant không thể có permission platform.
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_code, scope) REFERENCES platform.roles (code, scope),
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_code, scope) REFERENCES platform.permissions (code, scope)
);

CREATE TABLE platform.memberships (
    id         uuid        NOT NULL DEFAULT gen_random_uuid(),
    tenant_id  uuid        NOT NULL,
    user_id    uuid        NOT NULL,
    status     text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_memberships PRIMARY KEY (id),
    CONSTRAINT fk_memberships_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT fk_memberships_user FOREIGN KEY (user_id) REFERENCES platform.users (id),
    CONSTRAINT uq_memberships_tenant_user UNIQUE (tenant_id, user_id),
    CONSTRAINT ck_memberships_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REVOKED'))
);

CREATE INDEX ix_memberships_user_id ON platform.memberships (user_id);

CREATE TABLE platform.membership_roles (
    membership_id uuid NOT NULL,
    role_code     text NOT NULL,
    role_scope    text NOT NULL DEFAULT 'TENANT',

    CONSTRAINT pk_membership_roles PRIMARY KEY (membership_id, role_code),
    CONSTRAINT fk_membership_roles_membership FOREIGN KEY (membership_id) REFERENCES platform.memberships (id),
    -- Chỉ nhận role scope TENANT: không gán được PLATFORM_ADMIN qua membership.
    CONSTRAINT ck_membership_roles_tenant_scope CHECK (role_scope = 'TENANT'),
    CONSTRAINT fk_membership_roles_role FOREIGN KEY (role_code, role_scope) REFERENCES platform.roles (code, scope)
);

CREATE TABLE platform.user_platform_roles (
    user_id    uuid        NOT NULL,
    role_code  text        NOT NULL,
    role_scope text        NOT NULL DEFAULT 'PLATFORM',
    created_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_user_platform_roles PRIMARY KEY (user_id, role_code),
    CONSTRAINT fk_user_platform_roles_user FOREIGN KEY (user_id) REFERENCES platform.users (id),
    CONSTRAINT ck_user_platform_roles_platform_scope CHECK (role_scope = 'PLATFORM'),
    CONSTRAINT fk_user_platform_roles_role FOREIGN KEY (role_code, role_scope) REFERENCES platform.roles (code, scope)
);

-- ---------- Dữ liệu hệ thống ----------

INSERT INTO platform.roles (code, scope, data_scope) VALUES
    ('OWNER',          'TENANT',   'ORGANIZATION'),
    ('MANAGER',        'TENANT',   'ORGANIZATION'),
    ('TEACHER',        'TENANT',   'ASSIGNED_CLASSES'),
    ('ACCOUNTANT',     'TENANT',   'ORGANIZATION'),
    ('GUARDIAN',       'TENANT',   'LINKED_CHILDREN'),
    ('PLATFORM_ADMIN', 'PLATFORM', 'NONE');

INSERT INTO platform.permissions (code, scope) VALUES
    ('membership.manage',    'TENANT'),
    ('branch.read',          'TENANT'),
    ('branch.manage',        'TENANT'),
    ('teacher.read',         'TENANT'),
    ('teacher.manage',       'TENANT'),
    ('student.read',         'TENANT'),
    ('student.create',       'TENANT'),
    ('student.update',       'TENANT'),
    ('guardian.manage',      'TENANT'),
    ('class.read',           'TENANT'),
    ('class.manage',         'TENANT'),
    ('enrollment.manage',    'TENANT'),
    ('schedule.manage',      'TENANT'),
    ('attendance.read',      'TENANT'),
    ('attendance.write',     'TENANT'),
    ('tuition.read',         'TENANT'),
    ('tuition.manage',       'TENANT'),
    ('tuition.finalize',     'TENANT'),
    ('payment.read',         'TENANT'),
    ('payment.record',       'TENANT'),
    ('report.read',          'TENANT'),
    ('parent.read',          'TENANT'),
    ('platform.tenant.read',   'PLATFORM'),
    ('platform.tenant.manage', 'PLATFORM');

-- OWNER: mọi quyền tenant, trừ parent.read (dành riêng cho cổng phụ huynh).
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
SELECT 'OWNER', code, scope FROM platform.permissions WHERE scope = 'TENANT' AND code <> 'parent.read';

-- MANAGER: vận hành toàn tổ chức; chỉ XEM học phí/thu tiền/báo cáo, không chốt hóa đơn, không ghi thu, không phân quyền.
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
SELECT 'MANAGER', code, 'TENANT' FROM unnest(ARRAY[
    'branch.read', 'branch.manage', 'teacher.read', 'teacher.manage',
    'student.read', 'student.create', 'student.update', 'guardian.manage',
    'class.read', 'class.manage', 'enrollment.manage', 'schedule.manage',
    'attendance.read', 'attendance.write',
    'tuition.read', 'payment.read', 'report.read']) AS code;

-- TEACHER: lớp được phân công (lọc ở tầng dữ liệu), điểm danh; không có quyền tài chính.
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
SELECT 'TEACHER', code, 'TENANT' FROM unnest(ARRAY[
    'branch.read', 'teacher.read', 'student.read', 'class.read',
    'attendance.read', 'attendance.write']) AS code;

-- ACCOUNTANT: toàn tổ chức, phụ trách học phí và thu tiền.
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
SELECT 'ACCOUNTANT', code, 'TENANT' FROM unnest(ARRAY[
    'branch.read', 'student.read', 'class.read',
    'tuition.read', 'tuition.manage', 'tuition.finalize',
    'payment.read', 'payment.record', 'report.read']) AS code;

-- GUARDIAN: chỉ cổng phụ huynh (lọc theo con có liên kết giám hộ ở tầng dữ liệu).
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
VALUES ('GUARDIAN', 'parent.read', 'TENANT');

-- PLATFORM_ADMIN: chỉ quản trị tenant, không có permission nào đọc dữ liệu học viên (SEC-006).
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
SELECT 'PLATFORM_ADMIN', code, 'PLATFORM' FROM platform.permissions WHERE scope = 'PLATFORM';

-- ---------- Quyền của role runtime ----------
-- Danh mục role/permission chỉ đọc: đổi bằng migration.
GRANT SELECT ON platform.roles, platform.permissions, platform.role_permissions TO classos_platform;
-- Membership không xóa dòng, chỉ đổi trạng thái; id, tenant_id, user_id bất biến.
GRANT SELECT, INSERT ON platform.memberships TO classos_platform;
GRANT UPDATE (status, updated_at, version) ON platform.memberships TO classos_platform;
-- Đổi role = xóa và thêm lại dòng gán role.
GRANT SELECT, INSERT, DELETE ON platform.membership_roles TO classos_platform;
GRANT SELECT, INSERT, DELETE ON platform.user_platform_roles TO classos_platform;
