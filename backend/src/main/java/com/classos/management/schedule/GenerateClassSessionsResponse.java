package com.classos.management.schedule;

/** {@code created} buổi mới, {@code skipped} buổi bỏ qua vì đã có buổi trùng hoặc chồng giờ (chạy lại cùng yêu cầu thì {@code created = 0}). */
public record GenerateClassSessionsResponse(int created, int skipped) {
}
