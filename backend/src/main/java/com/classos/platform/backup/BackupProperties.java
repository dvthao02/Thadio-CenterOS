package com.classos.platform.backup;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình sao lưu (tiền tố {@code classos.backup}), chỉ worker dùng.
 *
 * @param directory thư mục lưu tệp, NGOÀI repo; để trống = chưa cấu hình, yêu cầu sao lưu bị báo lỗi
 * @param command lệnh chạy pg_dump, mỗi đối số một phần tử (không qua shell); mật khẩu đưa qua biến PGPASSWORD
 * @param dbHost máy chủ database nhìn từ nơi chạy lệnh; trống = lấy từ {@code classos.db.url}
 * @param dbPort cổng, tương tự
 */
@ConfigurationProperties("classos.backup")
public record BackupProperties(
		@DefaultValue("") String directory,
		@DefaultValue("pg_dump") List<String> command,
		@DefaultValue("") String dbHost,
		@DefaultValue("") String dbPort,
		@DefaultValue("30m") Duration timeout) {
}
