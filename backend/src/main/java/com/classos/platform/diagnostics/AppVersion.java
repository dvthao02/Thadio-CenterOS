package com.classos.platform.diagnostics;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;

/**
 * Phiên bản đang chạy: {@code classos.app-version} nếu đặt khi triển khai (ví dụ mã commit), nếu không thì phiên bản Maven kèm giờ build.
 * Chạy từ IDE hay test chưa đóng gói thì là {@code dev}.
 */
@Component
public class AppVersion {

	private static final DateTimeFormatter BUILD_TIME = DateTimeFormatter.ofPattern("yyyyMMdd.HHmm").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

	private final String value;

	AppVersion(@Value("${classos.app-version:}") String configured, ObjectProvider<BuildProperties> build) {
		if (!configured.isBlank()) {
			this.value = configured.strip();
		}
		else {
			BuildProperties properties = build.getIfAvailable();
			this.value = properties == null ? "dev"
					: properties.getVersion() + (properties.getTime() == null ? "" : "+" + BUILD_TIME.format(properties.getTime()));
		}
	}

	public String value() {
		return value;
	}

}
