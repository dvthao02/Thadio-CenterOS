package com.classos.platform.config;

import java.util.UUID;

import javax.sql.DataSource;

import org.apache.ibatis.session.LocalCacheScope;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import com.classos.common.persistence.UuidTypeHandler;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Kết nối và MyBatis cho schema {@code platform}, dùng role runtime {@code classos_platform}
 * (không có DDL). Tiến trình migration dùng profile {@code migrate-platform} và không nạp cấu hình này,
 * nên không bao giờ giữ credential runtime.
 *
 * <p>Cấu hình tường minh theo từng DataSource để thêm pool tenant (TASK-011) mà không phải làm lại.
 * Chỉ quét mapper trong các gói platform-schema ({@code com.classos.platform}, {@code com.classos.audit}, {@code com.classos.tenancy.registry}, {@code com.classos.identity}).
 */
@Configuration(proxyBeanMethods = false)
@Profile("!migrate-platform")
@MapperScan(
		basePackages = {"com.classos.platform", "com.classos.audit", "com.classos.tenancy.registry", "com.classos.identity"},
		annotationClass = org.apache.ibatis.annotations.Mapper.class,
		sqlSessionTemplateRef = "platformSqlSessionTemplate")
public class PlatformPersistenceConfig {

	@Bean
	@ConfigurationProperties("classos.db.platform")
	HikariDataSource platformDataSource() {
		return new HikariDataSource();
	}

	@Bean
	SqlSessionFactory platformSqlSessionFactory(@Qualifier("platformDataSource") DataSource dataSource)
			throws Exception {
		org.apache.ibatis.session.Configuration configuration = new org.apache.ibatis.session.Configuration();
		configuration.setMapUnderscoreToCamelCase(true);
		// Không dùng cache MyBatis: cache cấp hai tắt, cache cục bộ chỉ sống trong một câu lệnh
		// để không tái sử dụng kết quả giữa các ngữ cảnh khác nhau (AGENTS.md §6.3).
		configuration.setCacheEnabled(false);
		configuration.setLocalCacheScope(LocalCacheScope.STATEMENT);
		configuration.setDefaultStatementTimeout(15);
		configuration.getTypeHandlerRegistry().register(UUID.class, new UuidTypeHandler());

		SqlSessionFactoryBean factory = new SqlSessionFactoryBean();
		factory.setDataSource(dataSource);
		factory.setConfiguration(configuration);
		factory.setMapperLocations(new PathMatchingResourcePatternResolver().getResources("classpath:mapper/platform/*.xml"));
		return factory.getObject();
	}

	@Bean
	SqlSessionTemplate platformSqlSessionTemplate(@Qualifier("platformSqlSessionFactory") SqlSessionFactory factory) {
		return new SqlSessionTemplate(factory);
	}

	@Bean
	PlatformTransactionManager platformTransactionManager(@Qualifier("platformDataSource") DataSource dataSource) {
		return new DataSourceTransactionManager(dataSource);
	}

}
