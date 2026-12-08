package com.classos.platform.provisioning;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.flywaydb.core.api.MigrationVersion;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * Phiên bản schema tổ chức mà bản ứng dụng đang chạy cần, đọc từ tên file migration đóng gói kèm ứng dụng.
 * Không cần kết nối hay credential DDL nên API runtime dùng được.
 */
@Component
@Profile("!migrate-platform")
public class TenantSchemaCatalog {

	private static final Pattern VERSIONED = Pattern.compile("^V([0-9][0-9._]*?)__.*\\.sql$");

	private final String latestVersion;

	TenantSchemaCatalog(ProvisioningProperties properties) {
		this.latestVersion = scan(properties.tenantMigrationLocation());
	}

	public String latestVersion() {
		return latestVersion;
	}

	/** Đúng khi đã ghi nhận phiên bản, không còn lỗi và phiên bản trùng với bản ứng dụng đang chạy. */
	public boolean isCurrent(Optional<TenantSchemaState> state) {
		return state.filter(s -> s.errorCode == null && latestVersion.equals(s.version)).isPresent();
	}

	private static String scan(String locations) {
		PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
		MigrationVersion latest = null;
		String text = null;
		try {
			for (String location : locations.split(",")) {
				String pattern = location.trim().replaceFirst("^classpath:", "classpath*:") + "/V*__*.sql";
				for (Resource resource : resolver.getResources(pattern)) {
					Matcher matcher = VERSIONED.matcher(String.valueOf(resource.getFilename()));
					if (!matcher.matches()) {
						continue;
					}
					MigrationVersion version = MigrationVersion.fromVersion(matcher.group(1));
					if (latest == null || version.compareTo(latest) > 0) {
						latest = version;
						// Cùng cách viết với cột version trong lịch sử Flyway.
						text = version.getVersion();
					}
				}
			}
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Không đọc được danh sách migration tenant", ex);
		}
		if (text == null) {
			throw new IllegalStateException("Không tìm thấy migration tenant nào ở " + locations);
		}
		return text;
	}

}
