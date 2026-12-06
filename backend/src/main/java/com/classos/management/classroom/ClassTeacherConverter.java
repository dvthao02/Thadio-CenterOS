package com.classos.management.classroom;

import org.mapstruct.Mapper;

@Mapper
public interface ClassTeacherConverter {

	ClassTeacherResponse toResponse(ClassTeacher teacher);

}
