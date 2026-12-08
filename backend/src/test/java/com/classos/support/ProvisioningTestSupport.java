package com.classos.support;

import java.sql.SQLException;
import java.util.UUID;

/** Dữ liệu và truy vấn dùng chung cho test tạo schema tenant. */
public final class ProvisioningTestSupport {

	private ProvisioningTestSupport() {
	}

	public static String schemaOf(UUID tenantId) throws SQLException {
		return (String) TestPostgres.scalar("SELECT schema_name FROM platform.tenants WHERE id = ?", tenantId);
	}

	public static String tenantStatus(UUID tenantId) throws SQLException {
		return (String) TestPostgres.scalar("SELECT status FROM platform.tenants WHERE id = ?", tenantId);
	}

	public static String latestJobStatus(UUID tenantId) throws SQLException {
		return (String) TestPostgres.scalar(
				"SELECT status FROM platform.provision_jobs WHERE tenant_id = ? ORDER BY created_at DESC, id DESC LIMIT 1", tenantId);
	}

	public static String latestJobError(UUID tenantId) throws SQLException {
		return (String) TestPostgres.scalar(
				"SELECT error_code FROM platform.provision_jobs WHERE tenant_id = ? ORDER BY created_at DESC, id DESC LIMIT 1", tenantId);
	}

	public static int latestJobAttempts(UUID tenantId) throws SQLException {
		return ((Number) TestPostgres.scalar(
				"SELECT attempts FROM platform.provision_jobs WHERE tenant_id = ? ORDER BY created_at DESC, id DESC LIMIT 1", tenantId)).intValue();
	}

	public static boolean schemaExists(String schemaName) throws SQLException {
		return TestPostgres.scalar("SELECT 1 FROM pg_namespace WHERE nspname = ?", schemaName) != null;
	}

	/** Số dòng của một bảng trong schema tenant (đọc bằng role migration). Tên schema do test truyền vào, không phải đầu vào ngoài. */
	public static long count(String schemaName, String table) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + schemaName + "\"." + table)).longValue();
	}

	/** Phiên bản migration tenant mới nhất, đúng cách viết trong lịch sử Flyway (V001, V002... liên tiếp). */
	public static String latestTenantVersion() {
		return String.format("%03d", tenantMigrationCount());
	}

	/** Số migration tenant thật hiện có: test không được cứng "1" để thêm migration mới không làm vỡ test cũ. */
	public static long tenantMigrationCount() {
		try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files
				.list(java.nio.file.Path.of("src", "main", "resources", "db", "migration", "tenant"))) {
			return files.filter(path -> path.getFileName().toString().matches("V\\d+__.*\\.sql")).count();
		}
		catch (java.io.IOException ex) {
			throw new java.io.UncheckedIOException(ex);
		}
	}

}
