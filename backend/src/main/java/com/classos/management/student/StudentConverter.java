package com.classos.management.student;

import org.mapstruct.Mapper;

/** Chỉ có chiều entity → response (AGENTS.md §7). */
@Mapper
public interface StudentConverter {

	StudentResponse toResponse(Student student);

}
