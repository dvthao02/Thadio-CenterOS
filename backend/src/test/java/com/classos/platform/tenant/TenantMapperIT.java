package com.classos.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.session.LocalCacheScope;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;

import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantStatus;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.TestPostgres;

class TenantMapperIT extends AbstractIntegrationTest {

	@Autowired
	private TenantMapper tenantMapper;

	@Autowired
	private TenantService tenantService;

	@Autowired
	@Qualifier("platformSqlSessionFactory")
	private SqlSessionFactory sqlSessionFactory;

	@BeforeEach
	void clearTenants() throws SQLException {
		TestPostgres.clearTenants();
	}

	@Test
	@DisplayName("Thêm tenant rồi đọc lại đúng giá trị, kể cả enum và các cột mặc định")
	void shouldInsertAndFindTenantById() {
		Tenant tenant = tenant("lop-toan-co-a", "tnaaa111", TenantStatus.PROVISIONING);

		assertThat(tenantMapper.insert(tenant)).isEqualTo(1);

		Tenant found = tenantMapper.findById(tenant.getId()).orElseThrow();
		assertThat(found.getSlug()).isEqualTo("lop-toan-co-a");
		assertThat(found.getName()).isEqualTo("Tổ chức lop-toan-co-a");
		assertThat(found.getSchemaName()).isEqualTo("tnaaa111");
		assertThat(found.getStatus()).isEqualTo(TenantStatus.PROVISIONING);
		assertThat(found.getVersion()).isZero();
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getUpdatedAt()).isNotNull();
	}

	@Test
	@DisplayName("Không có tenant thì trả Optional rỗng")
	void shouldReturnEmptyWhenTenantMissing() {
		assertThat(tenantMapper.findById(UUID.randomUUID())).isEmpty();
		assertThat(tenantMapper.findBySchemaName("tnzzz999")).isEmpty();
	}

	@Test
	@DisplayName("Tìm tenant theo schema_name")
	void shouldFindTenantBySchemaName() {
		Tenant tenant = tenant("lop-toan-co-b", "tnaaa112", TenantStatus.ACTIVE);
		tenantMapper.insert(tenant);

		assertThat(tenantMapper.findBySchemaName("tnaaa112")).get()
				.extracting(Tenant::getId).isEqualTo(tenant.getId());
	}

	@Test
	@DisplayName("Phân trang theo limit và offset, không trùng và không sót dòng")
	void shouldPaginateWithLimitAndOffset() {
		for (int i = 1; i <= 3; i++) {
			tenantMapper.insert(tenant("lop-p" + i, "tnppp" + "00" + i, TenantStatus.ACTIVE));
		}

		List<Tenant> first = tenantMapper.list(null, 2, 0);
		List<Tenant> second = tenantMapper.list(null, 2, 2);

		assertThat(first).hasSize(2);
		assertThat(second).hasSize(1);
		assertThat(first).extracting(Tenant::getId).doesNotContainAnyElementsOf(second.stream().map(Tenant::getId).toList());
	}

	@Test
	@DisplayName("schema_name trùng được dịch thành DuplicateKeyException")
	void shouldThrowDuplicateKeyWhenSchemaNameRepeated() {
		tenantMapper.insert(tenant("lop-d1", "tnaaa113", TenantStatus.ACTIVE));

		assertThatThrownBy(() -> tenantMapper.insert(tenant("lop-d2", "tnaaa113", TenantStatus.ACTIVE)))
				.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	@DisplayName("Service báo TENANT_NOT_FOUND khi không có tenant")
	void shouldThrowTenantNotFoundWhenIdUnknown() {
		assertThatThrownBy(() -> tenantService.getTenant(UUID.randomUUID()))
				.isInstanceOfSatisfying(ApiException.class,
						e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TENANT_NOT_FOUND));
	}

	@Test
	@DisplayName("Service từ chối phân trang không hợp lệ hoặc vượt giới hạn")
	void shouldRejectInvalidPagination() {
		for (int[] args : new int[][] { { -1, 10 }, { 0, 0 }, { 0, TenantService.MAX_PAGE_SIZE + 1 } }) {
			assertThatThrownBy(() -> tenantService.listTenants(null, null, TenantSort.NEWEST, args[0], args[1]))
					.isInstanceOfSatisfying(ApiException.class,
							e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
		}
	}

	@Test
	@DisplayName("Service trả danh sách đúng trong giới hạn phân trang")
	void shouldListTenantsWithinPageLimit() {
		tenantMapper.insert(tenant("lop-l1", "tnlll001", TenantStatus.ACTIVE));
		tenantMapper.insert(tenant("lop-l2", "tnlll002", TenantStatus.ACTIVE));

		assertThat(tenantService.listTenants(null, null, TenantSort.NEWEST, 0, 1).items()).hasSize(1);
		assertThat(tenantService.listTenants(null, null, TenantSort.NEWEST, 0, TenantService.MAX_PAGE_SIZE).items()).hasSize(2);
	}

	@Test
	@DisplayName("MyBatis tắt cache cấp hai và chỉ giữ cache cục bộ trong một câu lệnh")
	void shouldDisableMyBatisCaches() {
		org.apache.ibatis.session.Configuration configuration = sqlSessionFactory.getConfiguration();

		assertThat(configuration.isCacheEnabled()).isFalse();
		assertThat(configuration.getLocalCacheScope()).isEqualTo(LocalCacheScope.STATEMENT);
	}

	private static Tenant tenant(String slug, String schemaName, TenantStatus status) {
		Tenant tenant = new Tenant();
		tenant.setId(UUID.randomUUID());
		tenant.setSlug(slug);
		tenant.setName("Tổ chức " + slug);
		tenant.setSchemaName(schemaName);
		tenant.setStatus(status);
		return tenant;
	}

}
