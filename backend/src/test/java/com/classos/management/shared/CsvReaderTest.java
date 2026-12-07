package com.classos.management.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.common.error.ApiException;
import com.classos.management.shared.CsvReader.Table;

class CsvReaderTest {

	private static Table read(String text, int max) {
		return CsvReader.read(text.getBytes(StandardCharsets.UTF_8), max);
	}

	@Test
	@DisplayName("Đọc dấu phẩy, BOM, CRLF, ô trong nháy kép chứa dấu phân cách, nháy đôi và xuống dòng; bỏ dòng trống; đánh số dòng theo tệp gốc")
	void shouldReadQuotedCells() {
		Table table = read("﻿a,b,c\r\n1,\"x,y\",\"he said \"\"hi\"\"\"\r\n\r\n2,\"dòng 1\ndòng 2\",z\r\n3,,", 10);

		assertThat(table.header()).containsExactly("a", "b", "c");
		assertThat(table.rows()).hasSize(3);
		assertThat(table.rows().get(0).cells()).containsExactly("1", "x,y", "he said \"hi\"");
		assertThat(table.rows().get(0).number()).isEqualTo(2);
		assertThat(table.rows().get(1).cells()).containsExactly("2", "dòng 1\ndòng 2", "z");
		assertThat(table.rows().get(1).number()).isEqualTo(4);
		assertThat(table.rows().get(2).cells()).containsExactly("3", "", "");
		assertThat(table.rows().get(2).number()).isEqualTo(6);
	}

	@Test
	@DisplayName("Tự nhận dấu chấm phẩy khi nhiều hơn dấu phẩy ở dòng tiêu đề (Excel tiếng Việt), dấu phẩy trong số thập phân không làm lệch")
	void shouldDetectSemicolon() {
		Table table = read("ten;diem\nAn;8,5\n", 10);

		assertThat(table.header()).containsExactly("ten", "diem");
		assertThat(table.rows().get(0).cells()).containsExactly("An", "8,5");
	}

	@Test
	@DisplayName("Từ chối tệp trống, nháy chưa đóng, quá số dòng cho phép và sai UTF-8")
	void shouldRejectBadInput() {
		assertThatThrownBy(() -> read("\n\n", 10)).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> read("a\n\"chưa đóng", 10)).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> read("a\n1\n2\n3\n", 2)).isInstanceOf(ApiException.class);
		assertThat(read("a\n1\n2\n", 2).rows()).hasSize(2);
		assertThatThrownBy(() -> CsvReader.read(new byte[] { 'a', '\n', (byte) 0xFF, (byte) 0xFE }, 10)).isInstanceOf(ApiException.class);
	}

	@Test
	@DisplayName("Dòng cuối không có xuống dòng vẫn được đọc")
	void shouldReadLastRowWithoutNewline() {
		assertThat(read("a,b\n1,2", 10).rows().get(0).cells()).isEqualTo(List.of("1", "2"));
	}

}
