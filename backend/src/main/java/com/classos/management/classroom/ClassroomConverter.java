package com.classos.management.classroom;

import org.mapstruct.Mapper;

@Mapper
public interface ClassroomConverter {

	ClassroomResponse toResponse(Classroom classroom);

}
