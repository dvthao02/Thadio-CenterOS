package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Chặn lỗi SQL injection phổ biến: mapper XML không được dùng ${...} (nối chuỗi trực tiếp vào SQL). */
class MapperXmlGuardTest {

	private static final Path MAPPER_DIR = Path.of("src", "main", "resources", "mapper");

	@Test
	@DisplayName("Mapper XML tồn tại và không chứa ${...}")
	void shouldNotUseStringSubstitutionInMapperXml() throws IOException {
		List<Path> mapperFiles;
		try (Stream<Path> files = Files.walk(MAPPER_DIR)) {
			mapperFiles = files.filter(path -> path.toString().endsWith(".xml")).toList();
		}

		assertThat(mapperFiles).as("phải có ít nhất một mapper XML").isNotEmpty();
		for (Path file : mapperFiles) {
			assertThat(Files.readString(file)).as("%s không được dùng ${...}", file).doesNotContain("${");
		}
	}

	@Test
	@DisplayName("Mapper tenant không được nhắc tới schema platform; mapper platform phải qualify mọi bảng bằng platform.")
	void shouldKeepTenantAndPlatformMappersApart() throws IOException {
		List<Path> tenantFiles = xmlFiles(MAPPER_DIR.resolve("tenant"));
		for (Path file : tenantFiles) {
			assertThat(stripComments(Files.readString(file))).as("%s (mapper tenant) không được nhắc tới platform.", file).doesNotContain("platform.");
		}

		List<Path> platformFiles = xmlFiles(MAPPER_DIR.resolve("platform"));
		assertThat(platformFiles).isNotEmpty();
		for (Path file : platformFiles) {
			java.util.regex.Matcher matcher = UNQUALIFIED_TABLE.matcher(stripComments(Files.readString(file)));
			while (matcher.find()) {
				org.junit.jupiter.api.Assertions.fail(file + ": bảng '" + matcher.group(2) + "' chưa qualify bằng platform. (search_path của pool platform không được dùng để chọn bảng)");
			}
		}
	}

	private static final java.util.regex.Pattern UNQUALIFIED_TABLE =
			java.util.regex.Pattern.compile("(?i)(?<!FOR\\s)(?<![<\\/])\\b(FROM|JOIN|INTO|UPDATE)\\s+(?!platform\\.)([a-z_][a-z0-9_]*)");

	private static List<Path> xmlFiles(Path dir) throws IOException {
		if (!Files.exists(dir)) {
			return List.of();
		}
		try (Stream<Path> files = Files.walk(dir)) {
			return files.filter(path -> path.toString().endsWith(".xml")).toList();
		}
	}

	private static String stripComments(String xml) {
		return xml.replaceAll("(?s)<!--.*?-->", "");
	}

}
