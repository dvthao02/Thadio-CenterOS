package com.classos.management.classroom;

import java.util.EnumSet;
import java.util.Set;

/** Vòng đời lớp (AGENTS.md §5.5): DRAFT → ACTIVE → COMPLETED → ARCHIVED; có thể lưu trữ sớm từ DRAFT/ACTIVE. */
public enum ClassStatus {
	DRAFT, ACTIVE, COMPLETED, ARCHIVED;

	public Set<ClassStatus> allowedTargets() {
		return switch (this) {
			case DRAFT -> EnumSet.of(ACTIVE, ARCHIVED);
			case ACTIVE -> EnumSet.of(COMPLETED, ARCHIVED);
			case COMPLETED -> EnumSet.of(ACTIVE, ARCHIVED);
			case ARCHIVED -> EnumSet.noneOf(ClassStatus.class);
		};
	}

	public boolean canMoveTo(ClassStatus target) {
		return allowedTargets().contains(target);
	}

	/** Lớp còn nhận ghi danh mới. */
	public boolean acceptsEnrollment() {
		return this == DRAFT || this == ACTIVE;
	}
}
