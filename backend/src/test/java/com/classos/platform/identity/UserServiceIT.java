package com.classos.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.TestPostgres;

class UserServiceIT extends AbstractIntegrationTest {

	@Autowired
	private UserService userService;

	@BeforeEach
	void clear() throws SQLException {
		TestPostgres.clearIdentity();
	}

	@Test
	@DisplayName("Tạo tài khoản chuẩn hóa email và số điện thoại, đặt trạng thái ACTIVE")
	void shouldNormalizeIdentifiersWhenCreatingUser() {
		User user = userService.createUser(" Hoa@Example.COM ", "090 123 4567", "  Cô Hoa  ", "mat-khau-123");

		assertThat(user.getEmail()).isEqualTo("hoa@example.com");
		assertThat(user.getPhoneE164()).isEqualTo("+84901234567");
		assertThat(user.getDisplayName()).isEqualTo("Cô Hoa");
		assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
	}

	@Test
	@DisplayName("Chỉ có số điện thoại hoặc chỉ có email đều tạo được; không có cả hai thì bị từ chối")
	void shouldRequireAtLeastOneIdentifier() {
		assertThat(userService.createUser(null, "0901234567", "A", "mat-khau-123").getEmail()).isNull();
		assertThat(userService.createUser("b@example.com", " ", "B", "mat-khau-123").getPhoneE164()).isNull();

		assertThatThrownBy(() -> userService.createUser(null, null, "C", "mat-khau-123"))
				.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
	}

	@Test
	@DisplayName("Email hoặc số điện thoại trùng (kể cả khác cách viết) bị từ chối bằng ràng buộc UNIQUE")
	void shouldRejectDuplicateIdentifiers() {
		userService.createUser("a@example.com", "0901234567", "A", "mat-khau-123");

		assertThatThrownBy(() -> userService.createUser("A@EXAMPLE.com", null, "B", "mat-khau-123"))
				.isInstanceOf(DuplicateKeyException.class);
		assertThatThrownBy(() -> userService.createUser(null, "+84901234567", "C", "mat-khau-123"))
				.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	@DisplayName("Mật khẩu yếu hoặc dữ liệu sai bị từ chối và không để lại bản ghi dở dang")
	void shouldRejectInvalidInputWithoutLeavingPartialRecords() throws SQLException {
		assertThatThrownBy(() -> userService.createUser("a@example.com", null, "A", "ngan")).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> userService.createUser("khong-hop-le", null, "A", "mat-khau-123")).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> userService.createUser("a@example.com", "abc", "A", "mat-khau-123")).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> userService.createUser("a@example.com", null, " ", "mat-khau-123")).isInstanceOf(ApiException.class);

		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.users")).intValue()).isZero();
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.credentials")).intValue()).isZero();
	}

	@Test
	@DisplayName("Tìm tài khoản đang hoạt động theo email hoặc số điện thoại (mọi cách viết); bị vô hiệu thì không thấy")
	void shouldFindActiveUserByIdentifier() throws SQLException {
		User user = userService.createUser("Chu@Example.com", "090 123 4567", "Chủ", "mat-khau-123");

		assertThat(userService.findActiveByIdentifier(" chu@example.com ")).get().extracting(User::getId).isEqualTo(user.getId());
		assertThat(userService.findActiveByIdentifier("+84901234567")).get().extracting(User::getId).isEqualTo(user.getId());
		assertThat(userService.findActiveByIdentifier("0901234567")).isPresent();
		assertThat(userService.findActiveByIdentifier("khac@example.com")).isEmpty();
		assertThat(userService.findActiveByIdentifier("rác")).isEmpty();
		assertThat(userService.findActiveByIdentifier(null)).isEmpty();

		TestPostgres.execute("UPDATE platform.users SET status = 'DISABLED'");
		assertThat(userService.findActiveByIdentifier("chu@example.com")).isEmpty();
	}

	@Test
	@DisplayName("Cấp quản trị platform: có role, ghi audit đúng một lần; cấp lại là no-op không audit thừa")
	void shouldGrantPlatformAdminOnceWithAudit() throws SQLException {
		User user = userService.createUser("admin@example.com", null, "Quản trị", "mat-khau-123");

		assertThat(userService.grantPlatformAdmin(user.getId())).isTrue();
		assertThat(userService.grantPlatformAdmin(user.getId())).isFalse();

		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.user_platform_roles WHERE user_id = ? AND role_code = 'PLATFORM_ADMIN'",
				user.getId())).intValue()).isEqualTo(1);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'platform_admin.granted' AND target_id = ?",
				user.getId())).intValue()).isEqualTo(1);
		assertThatThrownBy(() -> userService.grantPlatformAdmin(java.util.UUID.randomUUID())).isInstanceOf(ApiException.class);
	}

}
