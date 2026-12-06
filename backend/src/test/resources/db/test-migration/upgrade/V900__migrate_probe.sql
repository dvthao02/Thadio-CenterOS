-- Chỉ dùng trong test (TenantMigrationIT): giả lập một migration tenant mới.
CREATE TABLE migrate_probe (id int PRIMARY KEY, note text NOT NULL);
INSERT INTO migrate_probe VALUES (1, 'đã migrate');
