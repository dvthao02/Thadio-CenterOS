package com.classos.management.guardian;

import jakarta.validation.constraints.NotNull;

/** Liên kết (hoặc cập nhật/khôi phục liên kết) người giám hộ với học viên. */
public record LinkGuardianRequest(@NotNull GuardianRelationship relationship, boolean isPrimary) {
}
