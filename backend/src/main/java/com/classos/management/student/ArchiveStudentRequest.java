package com.classos.management.student;

import java.time.LocalDate;

/** {@code effectiveTo}: ngày học cuối cùng; bỏ trống là hôm nay. */
public record ArchiveStudentRequest(LocalDate effectiveTo) {
}
