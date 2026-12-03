package com.classos.common.web;

import java.util.List;

/** Trang kết quả có giới hạn; {@code totalItems} là tổng số dòng khớp bộ lọc. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems) {
}
