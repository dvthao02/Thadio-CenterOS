package com.classos.management.guardian;

import org.mapstruct.Mapper;

/** Chỉ có chiều entity → response (AGENTS.md §7). */
@Mapper
public interface GuardianConverter {

	GuardianResponse toResponse(Guardian guardian);

}
