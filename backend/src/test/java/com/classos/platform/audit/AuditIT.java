package com.classos.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;

import com.classos.support.AbstractIntegrationTest;
import com.classos.support.TestPostgres;

/** Audit: chỉ thêm (role runtime không sửa/xóa được), bắt buộc đi cùng transaction, ràng buộc dữ liệu. */
class AuditIT extends AbstractIntegrationTest {

	@Autowired
	private AuditService auditService;

	@BeforeEach
	void clear() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
	}

	@Test
	@DisplayName("Ghi audit ngoài transaction bị chặn: không có dấu vết mồ côi của thay đổi không tồn tại")
	void shouldRefuseAuditOutsideTransaction() throws SQLException {
		assertThatThrownBy(() -> auditService.record(AuditAction.TENANT_CREATED, UUID.randomUUID(), null, null, "X", null))
				.isInstanceOf(IllegalTransactionStateException.class);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events")).intValue()).isZero();
	}

	@Test
	@DisplayName("Role runtime chỉ đọc và thêm được audit; UPDATE, DELETE, TRUNCATE đều bị từ chối")
	void shouldBeAppendOnlyForRuntimeRole() throws SQLException {
		UUID id = UUID.randomUUID();
		TestPostgres.execute("INSERT INTO platform.audit_events (action, target_type, target_id) VALUES ('tenant.created', 'tenant', ?)", id);

		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				Statement statement = connection.createStatement()) {
			assertThat(statement.executeQuery("SELECT count(*) FROM platform.audit_events").next()).isTrue();
			statement.executeUpdate("INSERT INTO platform.audit_events (action, target_type, target_id) VALUES ('tenant.suspended', 'tenant', '" + id + "')");
			for (String sql : new String[] {
					"UPDATE platform.audit_events SET new_value = 'x'",
					"DELETE FROM platform.audit_events",
					"TRUNCATE platform.audit_events" }) {
				assertThatThrownBy(() -> statement.execute(sql)).as(sql)
						.isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
			}
		}
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events")).intValue()).isEqualTo(2);
	}

	@Test
	@DisplayName("Ràng buộc: định dạng action/target_type và mã lý do cố định (không văn bản tự do)")
	void shouldEnforceAuditConstraints() {
		String insert = "INSERT INTO platform.audit_events (action, target_type, target_id, reason) VALUES (?, ?, ?, ?)";
		UUID id = UUID.randomUUID();

		assertThatThrownBy(() -> TestPostgres.execute(insert, "TenantCreated", "tenant", id, null))
				.hasMessageContaining("ck_audit_events_action_format");
		assertThatThrownBy(() -> TestPostgres.execute(insert, "tenant.created", "Tenant!", id, null))
				.hasMessageContaining("ck_audit_events_target_type_format");
		assertThatThrownBy(() -> TestPostgres.execute(insert, "tenant.created", "tenant", id, "Nợ tiền, SĐT 0901234567"))
				.hasMessageContaining("ck_audit_events_reason");
	}

	@Test
	@DisplayName("Mọi AuditAction và ReasonCode trong code đều qua được ràng buộc của DB")
	void shouldAcceptEveryActionAndReasonCode() throws SQLException {
		for (AuditAction action : AuditAction.values()) {
			TestPostgres.execute("INSERT INTO platform.audit_events (action, target_type, target_id) VALUES (?, ?, ?)",
					action.code(), action.targetType(), UUID.randomUUID());
		}
		for (ReasonCode reason : ReasonCode.values()) {
			TestPostgres.execute("INSERT INTO platform.audit_events (action, target_type, target_id, reason) VALUES ('tenant.suspended', 'tenant', ?, ?)",
					UUID.randomUUID(), reason.name());
		}
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events")).intValue())
				.isEqualTo(AuditAction.values().length + ReasonCode.values().length);
	}

}
