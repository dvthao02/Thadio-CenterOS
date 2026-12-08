package com.classos.common.csv;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Một tệp CSV tải về: luôn là tệp đính kèm và không được cache vì có dữ liệu liên hệ, tiền. */
public record CsvFile(String fileName, byte[] content) {

	private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

	public ResponseEntity<byte[]> toResponse() {
		return ResponseEntity.ok().contentType(CSV)
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
				.header(HttpHeaders.CACHE_CONTROL, "no-store").body(content);
	}

}
