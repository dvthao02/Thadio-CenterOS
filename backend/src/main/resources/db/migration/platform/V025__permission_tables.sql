-- Hai bảng phân quyền tách biệt (PO duyệt 2026-12-08, ADR-028):
--   bảng 1: Toàn quyền ClassOS tự thêm vai cho nhân viên ClassOS (staff_roles);
--   bảng 2: chủ từng trung tâm đổi quyền của vai có sẵn và tự thêm vai (tenant_role_changes, tenant_roles).
-- Danh mục roles/permissions/role_permissions vẫn chỉ đổi bằng migration. Sau migration, quyền hiệu lực của mọi người giữ nguyên.

-- ---------- Tách quyền nhỏ hơn ----------
INSERT INTO platform.permissions (code, scope) VALUES
    ('guardian.read',                 'TENANT'),
    ('platform.subscription.manage',  'PLATFORM'),
    ('platform.owner.manage',         'PLATFORM'),
    ('platform.billing.read',         'PLATFORM'),
    ('platform.billing.record',       'PLATFORM'),
    ('platform.billing.void',         'PLATFORM'),
    ('platform.user.read',            'PLATFORM'),
    ('platform.user.recover',         'PLATFORM'),
    ('platform.support.read',         'PLATFORM'),
    ('platform.announcement.manage',  'PLATFORM'),
    ('platform.system.read',          'PLATFORM'),
    ('platform.diagnostics.read',     'PLATFORM'),
    ('platform.backup.read',          'PLATFORM'),
    ('platform.access.manage',        'PLATFORM');

INSERT INTO platform.role_permissions (role_code, permission_code, scope)
SELECT 'PLATFORM_ADMIN', p.code, p.scope FROM platform.permissions p
WHERE p.scope = 'PLATFORM'
  AND NOT EXISTS (SELECT 1 FROM platform.role_permissions rp WHERE rp.role_code = 'PLATFORM_ADMIN' AND rp.permission_code = p.code);

-- platform.billing.manage được thay bằng ba quyền read/record/void.
DELETE FROM platform.role_permissions WHERE permission_code = 'platform.billing.manage';
DELETE FROM platform.permissions WHERE code = 'platform.billing.manage';

-- Ai đang sửa được người giám hộ thì vẫn xem được.
INSERT INTO platform.role_permissions (role_code, permission_code, scope) VALUES
    ('OWNER',   'guardian.read', 'TENANT'),
    ('MANAGER', 'guardian.read', 'TENANT');

-- ---------- Bảng 1: vai của nhân viên ClassOS ----------
CREATE TABLE platform.staff_roles (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    name       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_staff_roles PRIMARY KEY (id),
    CONSTRAINT ck_staff_roles_name CHECK (char_length(name) BETWEEN 1 AND 60)
);
CREATE UNIQUE INDEX uq_staff_roles_name ON platform.staff_roles (lower(name));

CREATE TABLE platform.staff_role_permissions (
    staff_role_id   uuid NOT NULL,
    permission_code text NOT NULL,
    scope           text NOT NULL DEFAULT 'PLATFORM',

    CONSTRAINT pk_staff_role_permissions PRIMARY KEY (staff_role_id, permission_code),
    CONSTRAINT fk_staff_role_permissions_role FOREIGN KEY (staff_role_id) REFERENCES platform.staff_roles (id),
    CONSTRAINT ck_staff_role_permissions_scope CHECK (scope = 'PLATFORM'),
    CONSTRAINT fk_staff_role_permissions_permission FOREIGN KEY (permission_code, scope) REFERENCES platform.permissions (code, scope),
    -- Chỉ vai Toàn quyền được phân quyền cho người khác: vai tự thêm không tự nâng quyền được.
    CONSTRAINT ck_staff_role_permissions_not_access CHECK (permission_code <> 'platform.access.manage')
);

CREATE TABLE platform.user_staff_roles (
    user_id       uuid        NOT NULL,
    staff_role_id uuid        NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_user_staff_roles PRIMARY KEY (user_id, staff_role_id),
    CONSTRAINT fk_user_staff_roles_user FOREIGN KEY (user_id) REFERENCES platform.users (id),
    CONSTRAINT fk_user_staff_roles_role FOREIGN KEY (staff_role_id) REFERENCES platform.staff_roles (id)
);
CREATE INDEX ix_user_staff_roles_role ON platform.user_staff_roles (staff_role_id);

-- Quyền platform hiệu lực của một tài khoản: vai hệ thống cộng vai tự thêm.
CREATE VIEW platform.user_platform_grants AS
    SELECT upr.user_id, rp.permission_code
    FROM platform.user_platform_roles upr
    JOIN platform.role_permissions rp ON rp.role_code = upr.role_code AND rp.scope = upr.role_scope
    UNION ALL
    SELECT usr.user_id, srp.permission_code
    FROM platform.user_staff_roles usr
    JOIN platform.staff_role_permissions srp ON srp.staff_role_id = usr.staff_role_id;

-- ---------- Bảng 2: phân quyền trong một trung tâm ----------

-- Chỉ lưu chỗ KHÁC mặc định, nên quyền mới thêm vào vai ở bản sau vẫn tới được trung tâm đã tùy chỉnh.
CREATE TABLE platform.tenant_role_changes (
    tenant_id       uuid    NOT NULL,
    role_code       text    NOT NULL,
    role_scope      text    NOT NULL DEFAULT 'TENANT',
    permission_code text    NOT NULL,
    is_granted      boolean NOT NULL,

    CONSTRAINT pk_tenant_role_changes PRIMARY KEY (tenant_id, role_code, permission_code),
    CONSTRAINT fk_tenant_role_changes_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT ck_tenant_role_changes_scope CHECK (role_scope = 'TENANT'),
    CONSTRAINT fk_tenant_role_changes_role FOREIGN KEY (role_code, role_scope) REFERENCES platform.roles (code, scope),
    CONSTRAINT fk_tenant_role_changes_permission FOREIGN KEY (permission_code, role_scope) REFERENCES platform.permissions (code, scope),
    -- Chủ và người giám hộ không đổi được.
    CONSTRAINT ck_tenant_role_changes_editable_role CHECK (role_code IN ('MANAGER', 'TEACHER', 'ACCOUNTANT')),
    CONSTRAINT ck_tenant_role_changes_locked CHECK (permission_code NOT IN
        ('membership.manage', 'settings.manage', 'data.export', 'parent.read', 'branch.read')),
    -- Giáo viên chỉ dạy lớp được giao: không bao giờ cấp quyền tiền.
    CONSTRAINT ck_tenant_role_changes_teacher_no_money CHECK (role_code <> 'TEACHER' OR NOT is_granted
        OR (permission_code NOT LIKE 'tuition.%' AND permission_code NOT LIKE 'payment.%' AND permission_code <> 'report.read'))
);

-- Số phiên bản theo (trung tâm, vai) để hai chủ sửa cùng lúc không đè nhau.
CREATE TABLE platform.tenant_role_versions (
    tenant_id uuid   NOT NULL,
    role_code text   NOT NULL,
    version   bigint NOT NULL,

    CONSTRAINT pk_tenant_role_versions PRIMARY KEY (tenant_id, role_code),
    CONSTRAINT fk_tenant_role_versions_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id)
);

CREATE TABLE platform.tenant_roles (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    tenant_id  uuid        NOT NULL,
    name       text        NOT NULL,
    data_scope text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_tenant_roles PRIMARY KEY (id),
    CONSTRAINT uq_tenant_roles_id_tenant UNIQUE (id, tenant_id),
    CONSTRAINT fk_tenant_roles_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT ck_tenant_roles_name CHECK (char_length(name) BETWEEN 1 AND 60),
    CONSTRAINT ck_tenant_roles_data_scope CHECK (data_scope IN ('ORGANIZATION', 'ASSIGNED_CLASSES'))
);
CREATE UNIQUE INDEX uq_tenant_roles_name ON platform.tenant_roles (tenant_id, lower(name));

CREATE TABLE platform.tenant_role_permissions (
    tenant_role_id  uuid NOT NULL,
    permission_code text NOT NULL,
    scope           text NOT NULL DEFAULT 'TENANT',

    CONSTRAINT pk_tenant_role_permissions PRIMARY KEY (tenant_role_id, permission_code),
    CONSTRAINT fk_tenant_role_permissions_role FOREIGN KEY (tenant_role_id) REFERENCES platform.tenant_roles (id),
    CONSTRAINT ck_tenant_role_permissions_scope CHECK (scope = 'TENANT'),
    CONSTRAINT fk_tenant_role_permissions_permission FOREIGN KEY (permission_code, scope) REFERENCES platform.permissions (code, scope),
    CONSTRAINT ck_tenant_role_permissions_locked CHECK (permission_code NOT IN
        ('membership.manage', 'settings.manage', 'data.export', 'parent.read'))
);

-- Khóa ngoại kép theo tenant_id: không thể gán vai của trung tâm này cho thành viên của trung tâm khác.
ALTER TABLE platform.memberships ADD CONSTRAINT uq_memberships_id_tenant UNIQUE (id, tenant_id);

CREATE TABLE platform.membership_tenant_roles (
    membership_id  uuid NOT NULL,
    tenant_id      uuid NOT NULL,
    tenant_role_id uuid NOT NULL,

    CONSTRAINT pk_membership_tenant_roles PRIMARY KEY (membership_id, tenant_role_id),
    CONSTRAINT fk_membership_tenant_roles_membership FOREIGN KEY (membership_id, tenant_id) REFERENCES platform.memberships (id, tenant_id),
    CONSTRAINT fk_membership_tenant_roles_role FOREIGN KEY (tenant_role_id, tenant_id) REFERENCES platform.tenant_roles (id, tenant_id)
);
CREATE INDEX ix_membership_tenant_roles_role ON platform.membership_tenant_roles (tenant_role_id);

-- Mọi vai đang gán cho một thành viên; role_key là mã vai có sẵn hoặc id của vai tự thêm.
CREATE VIEW platform.membership_assigned_roles AS
    SELECT mr.membership_id, mr.role_code AS role_key, r.data_scope
    FROM platform.membership_roles mr
    JOIN platform.roles r ON r.code = mr.role_code AND r.scope = mr.role_scope
    UNION ALL
    SELECT a.membership_id, t.id::text, t.data_scope
    FROM platform.membership_tenant_roles a
    JOIN platform.tenant_roles t ON t.id = a.tenant_role_id;

-- Quyền hiệu lực của một thành viên, theo từng vai: mặc định trừ chỗ trung tâm bỏ, cộng chỗ trung tâm thêm, cộng vai tự thêm.
CREATE VIEW platform.membership_grants AS
    SELECT mr.membership_id, mr.role_code AS role_key, rp.permission_code
    FROM platform.membership_roles mr
    JOIN platform.memberships m ON m.id = mr.membership_id
    JOIN platform.role_permissions rp ON rp.role_code = mr.role_code AND rp.scope = mr.role_scope
    WHERE NOT EXISTS (SELECT 1 FROM platform.tenant_role_changes c
                      WHERE c.tenant_id = m.tenant_id AND c.role_code = mr.role_code
                        AND c.permission_code = rp.permission_code AND NOT c.is_granted)
    UNION ALL
    SELECT mr.membership_id, mr.role_code, c.permission_code
    FROM platform.membership_roles mr
    JOIN platform.memberships m ON m.id = mr.membership_id
    JOIN platform.tenant_role_changes c ON c.tenant_id = m.tenant_id AND c.role_code = mr.role_code AND c.is_granted
    UNION ALL
    SELECT a.membership_id, a.tenant_role_id::text, p.permission_code
    FROM platform.membership_tenant_roles a
    JOIN platform.tenant_role_permissions p ON p.tenant_role_id = a.tenant_role_id;

-- ---------- Quyền của role runtime ----------
GRANT SELECT, INSERT, DELETE ON platform.staff_roles, platform.staff_role_permissions, platform.user_staff_roles TO classos_platform;
GRANT UPDATE (name, updated_at, version) ON platform.staff_roles TO classos_platform;
GRANT SELECT, INSERT, DELETE ON platform.tenant_role_changes TO classos_platform;
GRANT SELECT, INSERT ON platform.tenant_role_versions TO classos_platform;
GRANT UPDATE (version) ON platform.tenant_role_versions TO classos_platform;
GRANT SELECT, INSERT, DELETE ON platform.tenant_roles, platform.tenant_role_permissions, platform.membership_tenant_roles TO classos_platform;
GRANT UPDATE (name, updated_at, version) ON platform.tenant_roles TO classos_platform;
GRANT SELECT ON platform.user_platform_grants, platform.membership_assigned_roles, platform.membership_grants TO classos_platform;
