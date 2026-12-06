package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Biện pháp bù đắp cho rủi ro "schema không phải ranh giới cứng" (TASK-012, ADR-019): SQL của mapper tenant (XML và annotation
 * trong management/learning) không được tự chọn schema, tự đổi search_path hay đổi role. Mọi truy vấn tenant phải dùng tên bảng
 * trần để search_path của transaction (đã đặt bởi TenantTransactionManager) quyết định tenant.
 */
class TenantMapperSqlGuardTest {

	private static final List<Path> SOURCE_ROOTS = List.of(
			Path.of("src", "main", "resources", "mapper", "tenant"),
			Path.of("src", "main", "java", "com", "classos", "management"),
			Path.of("src", "main", "java", "com", "classos", "learning"));

	/** Tên schema tenant do server sinh: tn + 6 ký tự. */
	private static final Pattern TENANT_SCHEMA_NAME = Pattern.compile("\\btn[a-z0-9]{6}\\b");
	/** Tên bảng có tiền tố schema sau FROM/JOIN/INTO/UPDATE/TABLE: schema.bang hoặc "schema"."bang". */
	private static final Pattern QUALIFIED_TABLE = Pattern.compile(
			"(?i)\\b(?:FROM|JOIN|INTO|UPDATE|TABLE)\\s+(?:ONLY\\s+)?\"?[a-z_][a-z0-9_]*\"?\\s*\\.\\s*\"?[a-z_][a-z0-9_]*");
	private static final Pattern CONTEXT_TAMPERING = Pattern.compile(
			"(?i)\\b(?:search_path|set_config|set\\s+(?:local\\s+|session\\s+)?role|set\\s+session\\s+authorization|reset\\s+role|reset\\s+all|current_setting)\\b");
	private static final Pattern DDL_OR_PRIVILEGE = Pattern.compile(
			"(?i)\\b(?:CREATE|ALTER|DROP|TRUNCATE|GRANT|REVOKE|COPY)\\s+(?:TABLE|SCHEMA|ROLE|USER|FUNCTION|EXTENSION|INDEX|VIEW|DATABASE|SEQUENCE|PROGRAM|ALL|\\()");

	@Test
	@DisplayName("Mapper tenant không viết tên schema tường minh, không đổi search_path/role, không có DDL hay GRANT")
	void shouldKeepTenantMapperSqlFreeOfSchemaAndContextTricks() throws IOException {
		List<String> violations = new ArrayList<>();
		for (Path root : SOURCE_ROOTS) {
			if (!Files.exists(root)) {
				continue;
			}
			try (Stream<Path> files = Files.walk(root)) {
				for (Path file : files.filter(path -> path.toString().endsWith(".xml") || path.toString().endsWith(".java")).toList()) {
					violations.addAll(findViolations(file.toString(), Files.readString(file)));
				}
			}
		}
		assertThat(violations).as("SQL tenant phải dùng tên bảng trần; xem ADR-019").isEmpty();
	}

	@Test
	@DisplayName("Bộ kiểm tra không vô hiệu: nhận ra từng kiểu SQL vượt schema mẫu")
	void shouldDetectKnownBadSql() {
		for (String bad : List.of(
				"SELECT * FROM tnk7m2qx.students",
				"SELECT * FROM \"tnk7m2qx\".students",
				"SELECT * FROM other_schema.students s",
				"INSERT INTO platform.audit_events (id) VALUES (1)",
				"UPDATE tn7k2m9x.students SET name = 'x'",
				"SELECT a.id FROM students a JOIN tnk7m2qx.invoices i ON i.student_id = a.id",
				"SELECT set_config('search_path', 'tnk7m2qx', true)",
				"SET LOCAL search_path TO tnk7m2qx",
				"SET ROLE classos_migration",
				"DROP TABLE students",
				"GRANT ALL ON students TO PUBLIC",
				"TRUNCATE TABLE students")) {
			assertThat(findViolations("mẫu", bad)).as(bad).isNotEmpty();
		}
		for (String good : List.of(
				"SELECT id, full_name FROM students WHERE id = #{id}",
				"SELECT s.id FROM students s JOIN enrollments e ON e.student_id = s.id",
				"INSERT INTO students (id, full_name) VALUES (#{id}, #{fullName})",
				"UPDATE students SET full_name = #{fullName} WHERE id = #{id}",
				"SELECT count(*) FROM students -- chú thích về schema")) {
			assertThat(findViolations("mẫu", good)).as(good).isEmpty();
		}
	}

	private static List<String> findViolations(String name, String source) {
		String code = source.replaceAll("(?m)^\\s*//.*$", "").replaceAll("(?s)<!--.*?-->", "").replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("--[^\\n]*", "");
		List<String> found = new ArrayList<>();
		for (Pattern pattern : List.of(TENANT_SCHEMA_NAME, QUALIFIED_TABLE, CONTEXT_TAMPERING, DDL_OR_PRIVILEGE)) {
			var matcher = pattern.matcher(code);
			while (matcher.find()) {
				found.add(name + ": '" + matcher.group().strip() + "'");
			}
		}
		return found;
	}

}
