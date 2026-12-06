package com.classos.management.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CsvWriterTest {

	@Test
	@DisplayName("Có BOM UTF-8, xuống dòng CRLF và giữ nguyên tiếng Việt")
	void shouldWriteBomAndCrlf() {
		byte[] bytes = new CsvWriter().row(List.of("Học viên", "Còn nợ")).row(List.of("Nguyễn An", CsvWriter.number("300000"))).toBytes();
		assertThat(Arrays.copyOf(bytes, 3)).containsExactly((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
		assertThat(new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8)).isEqualTo("Học viên,Còn nợ\r\nNguyễn An,300000\r\n");
	}

	@Test
	@DisplayName("Ô chứa dấu phẩy, nháy kép hoặc xuống dòng được bao nháy và nhân đôi nháy")
	void shouldQuoteSpecialCharacters() {
		assertThat(CsvWriter.cell("a,b")).isEqualTo("\"a,b\"");
		assertThat(CsvWriter.cell("nói \"xin chào\"")).isEqualTo("\"nói \"\"xin chào\"\"\"");
		assertThat(CsvWriter.cell("dòng 1\ndòng 2")).isEqualTo("\"dòng 1\ndòng 2\"");
		assertThat(CsvWriter.cell(null)).isEmpty();
		assertThat(CsvWriter.cell("bình thường")).isEqualTo("bình thường");
	}

	@Test
	@DisplayName("Chống CSV injection: ô văn bản bắt đầu bằng = + - @ tab CR bị thêm dấu nháy đơn; số âm dạng Number giữ nguyên")
	void shouldNeutralizeFormulas() {
		assertThat(CsvWriter.cell("=HYPERLINK(\"http://x\")")).isEqualTo("\"'=HYPERLINK(\"\"http://x\"\")\"");
		assertThat(CsvWriter.cell("+84901234567")).isEqualTo("\"'+84901234567\"");
		assertThat(CsvWriter.cell("-1+1")).isEqualTo("\"'-1+1\"");
		assertThat(CsvWriter.cell("@SUM(A1)")).isEqualTo("\"'@SUM(A1)\"");
		assertThat(CsvWriter.cell("\tabc")).isEqualTo("\"'\tabc\"");
		assertThat(CsvWriter.cell(CsvWriter.number("-50000"))).isEqualTo("-50000");
		assertThat(CsvWriter.cell("a=b")).isEqualTo("a=b");
	}

}
