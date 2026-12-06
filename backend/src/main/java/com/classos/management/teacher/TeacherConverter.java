package com.classos.management.teacher;

import org.mapstruct.Mapper;

/** Chỉ có chiều entity → response (AGENTS.md §7); không bao giờ nhận dữ liệu từ request để gán trường do server quản. */
@Mapper
public interface TeacherConverter {

	TeacherResponse toResponse(Teacher teacher);

}
