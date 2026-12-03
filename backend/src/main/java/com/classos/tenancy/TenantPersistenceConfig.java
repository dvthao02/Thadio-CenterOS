package com.classos.tenancy;

import java.util.UUID;

import javax.sql.DataSource;

import org.apache.ibatis.session.LocalCacheScope;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.transaction.PlatformTransactionManager;

import com.classos.common.persistence.UuidTypeHandler;
import com.classos.tenancy.registry.TenantMapper;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Kết nối và MyBatis cho dữ liệu của các tenant, dùng role {@code classos_tenant} (không DDL, không thấy schema platform).
 * Một pool cho mọi tenant (không pool theo tenant). Mọi connection mới có {@code search_path = pg_catalog}: truy vấn ngoài
 * transaction tenant không tìm thấy bảng nào thay vì rơi vào một schema bất kỳ. Mapper tenant ở gói {@code com.classos.management} và {@code com.classos.learning}
 * và XML ở {@code mapper/tenant}; tách khỏi mapper platform.
 *
 * <p>Tắt bằng {@code classos.tenancy.enabled=false} (profile create-user và provision-worker không cần pool này).
 */
@Configuration(proxyBeanMethods = false)
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
@MapperScan(
		basePackages = {"com.classos.management", "com.classos.learning"},
		annotationClass = org.apache.ibatis.annotations.Mapper.class,
		sqlSessionTemplateRef = "tenantSqlSessionTemplate")
public class TenantPersistenceConfig {

	@Bean
	@ConfigurationProperties("classos.db.tenant")
	HikariDataSource tenantDataSource() {
		HikariDataSource dataSource = new HikariDataSource();
		dataSource.setConnectionInitSql("SET search_path = " + TenantSearchPath.DEFAULT);
		return dataSource;
	}

	@Bean
	SqlSessionFactory tenantSqlSessionFactory(@Qualifier("tenantDataSource") DataSource dataSource) throws Exception {
		org.apache.ibatis.session.Configuration configuration = new org.apache.ibatis.session.Configuration();
		configuration.setMapUnderscoreToCamelCase(true);
		// Không cache giữa các ngữ cảnh tenant: cache cấp hai tắt, cache cục bộ chỉ sống trong một câu lệnh (AGENTS.md §6.3).
		configuration.setCacheEnabled(false);
		configuration.setLocalCacheScope(LocalCacheScope.STATEMENT);
		configuration.setDefaultStatementTimeout(15);
		configuration.getTypeHandlerRegistry().register(UUID.class, new UuidTypeHandler());

		SqlSessionFactoryBean factory = new SqlSessionFactoryBean();
		factory.setDataSource(dataSource);
		factory.setConfiguration(configuration);
		factory.setMapperLocations(new PathMatchingResourcePatternResolver().getResources("classpath*:mapper/tenant/*.xml"));
		return factory.getObject();
	}

	@Bean
	SqlSessionTemplate tenantSqlSessionTemplate(@Qualifier("tenantSqlSessionFactory") SqlSessionFactory factory) {
		return new SqlSessionTemplate(factory);
	}

	@Bean
	TenantContextSource tenantContextSource() {
		return new TenantContextSource();
	}

	@Bean
	TenantRegistry tenantRegistry(TenantMapper tenantMapper) {
		return new TenantRegistry(tenantMapper);
	}

	@Bean
	TenantTransactionManager tenantTransactionManager(@Qualifier("tenantDataSource") DataSource dataSource,
			TenantContextSource contextSource, TenantRegistry registry) {
		return new TenantTransactionManager(dataSource, contextSource, registry);
	}

	@Bean
	TenantExecutor tenantExecutor(TenantContextSource contextSource, TenantRegistry registry,
			@Qualifier("tenantTransactionManager") PlatformTransactionManager tenantTransactionManager) {
		return new TenantExecutor(contextSource, registry, tenantTransactionManager);
	}

}
