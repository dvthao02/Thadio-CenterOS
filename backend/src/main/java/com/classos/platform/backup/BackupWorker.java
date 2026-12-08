package com.classos.platform.backup;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import com.classos.platform.provisioning.WorkerTask;

/**
 * Chạy pg_dump (dạng custom) cho yêu cầu sao lưu từ web, bằng role {@code classos_migration} (sở hữu mọi schema).
 * Ghi ra tệp tạm rồi mới đổi tên, nên tệp {@code .dump} luôn là tệp hoàn chỉnh; kèm tệp {@code .sha256} như backup.ps1.
 * Không sao lưu role cấp cluster (dùng backup.ps1 khi cần dựng máy mới) và không tự xóa bản cũ.
 */
@Component
@ConditionalOnProperty(prefix = "classos.provisioning", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(BackupProperties.class)
class BackupWorker implements WorkerTask {

	private static final Logger log = LoggerFactory.getLogger(BackupWorker.class);
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
	private static final byte[] CUSTOM_FORMAT_HEADER = "PGDMP".getBytes(StandardCharsets.US_ASCII);

	private final BackupMapper mapper;
	private final BackupProperties properties;
	private final Clock clock;
	private final String jdbcUrl;
	private final String user;
	private final String password;

	BackupWorker(BackupMapper mapper, BackupProperties properties, Clock clock,
			@Value("${classos.db.url}") String jdbcUrl,
			@Value("${classos.db.migration-user}") String user,
			@Value("${classos.db.migration-password}") String password) {
		this.mapper = mapper;
		this.properties = properties;
		this.clock = clock;
		this.jdbcUrl = jdbcUrl;
		this.user = user;
		this.password = password;
	}

	@Override
	public boolean runNext(Runnable keepAlive) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		mapper.failInterrupted(now.minus(properties.timeout()).minus(Duration.ofMinutes(5)), now);
		UUID id = mapper.claim(now);
		if (id == null) {
			return false;
		}
		try {
			Dump dump = dump(keepAlive);
			mapper.succeed(id, dump.fileName(), dump.size(), dump.sha256(), OffsetDateTime.now(clock));
			log.info("Sao lưu xong: {} ({} byte)", dump.fileName(), dump.size());
		}
		catch (BackupFailed failed) {
			log.warn("Sao lưu thất bại: {}", failed.code, failed);
			mapper.fail(id, failed.code, OffsetDateTime.now(clock));
		}
		return true;
	}

	private record Dump(String fileName, long size, String sha256) {
	}

	private static final class BackupFailed extends Exception {

		private final String code;

		private BackupFailed(String code, String message, Throwable cause) {
			super(message, cause);
			this.code = code;
		}

	}

	private Dump dump(Runnable keepAlive) throws BackupFailed {
		if (properties.directory().isBlank()) {
			throw new BackupFailed("NOT_CONFIGURED", "Chưa đặt classos.backup.directory (CLASSOS_BACKUP_DIR)", null);
		}
		String name = "classos-" + STAMP.format(OffsetDateTime.now(clock).atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh"))) + "-web.dump";
		Path partial = null;
		Path errors = null;
		Process process = null;
		try {
			Path directory = Files.createDirectories(Path.of(properties.directory()));
			Path target = directory.resolve(name);
			partial = Files.createTempFile(directory, name, ".part");
			errors = Files.createTempFile("classos-pg-dump", ".err");
			ProcessBuilder builder = new ProcessBuilder(arguments()).redirectOutput(partial.toFile()).redirectError(errors.toFile());
			// Mật khẩu đi qua biến môi trường, không nằm trên dòng lệnh (ai xem danh sách tiến trình cũng đọc được).
			builder.environment().put("PGPASSWORD", password);
			process = builder.start();
			long deadline = System.nanoTime() + properties.timeout().toNanos();
			while (!process.waitFor(10, TimeUnit.SECONDS)) {
				if (System.nanoTime() > deadline) {
					throw new BackupFailed("TIMEOUT", "pg_dump chạy quá " + properties.timeout(), null);
				}
				keepAlive.run();
			}
			if (process.exitValue() != 0) {
				throw new BackupFailed("DUMP_FAILED", "pg_dump thoát mã " + process.exitValue() + ": " + head(errors), null);
			}
			requireCustomFormat(partial);
			String sha256 = sha256(partial);
			Files.move(partial, target, StandardCopyOption.ATOMIC_MOVE);
			Files.writeString(directory.resolve(name + ".sha256"), sha256 + "  " + name + System.lineSeparator(), StandardCharsets.US_ASCII);
			return new Dump(name, Files.size(target), sha256);
		}
		catch (IOException ex) {
			throw new BackupFailed("DUMP_FAILED", "Không chạy được pg_dump hoặc không ghi được tệp", ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new BackupFailed("INTERRUPTED", "Worker bị dừng khi đang sao lưu", ex);
		}
		finally {
			if (process != null && process.isAlive()) {
				process.destroyForcibly();
			}
			delete(partial);
			delete(errors);
		}
	}

	private List<String> arguments() {
		URI url = URI.create(jdbcUrl.substring("jdbc:".length()));
		List<String> arguments = new ArrayList<>(properties.command());
		arguments.addAll(List.of(
				"--host", properties.dbHost().isBlank() ? url.getHost() : properties.dbHost(),
				"--port", properties.dbPort().isBlank() ? String.valueOf(url.getPort() < 0 ? 5432 : url.getPort()) : properties.dbPort(),
				"--username", user,
				"--dbname", url.getPath().substring(1),
				"--format=custom", "--no-password"));
		return arguments;
	}

	private static void requireCustomFormat(Path file) throws IOException, BackupFailed {
		try (InputStream in = Files.newInputStream(file)) {
			if (!Arrays.equals(in.readNBytes(CUSTOM_FORMAT_HEADER.length), CUSTOM_FORMAT_HEADER)) {
				throw new BackupFailed("DUMP_FAILED", "Đầu ra không phải tệp pg_dump dạng custom", null);
			}
		}
	}

	private static String sha256(Path file) throws IOException {
		try (InputStream in = Files.newInputStream(file)) {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] buffer = new byte[65536];
			for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
				digest.update(buffer, 0, read);
			}
			return HexFormat.of().withUpperCase().formatHex(digest.digest());
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static String head(Path errors) throws IOException {
		try (InputStream in = Files.newInputStream(errors)) {
			return new String(in.readNBytes(500), StandardCharsets.UTF_8).strip();
		}
	}

	private static void delete(Path file) {
		if (file != null) {
			try {
				Files.deleteIfExists(file);
			}
			catch (IOException ex) {
				log.warn("Không xóa được tệp tạm {}", file.getFileName(), ex);
			}
		}
	}

}
