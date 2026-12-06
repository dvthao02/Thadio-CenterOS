package com.classos.management.enrollment;

import org.mapstruct.Mapper;

@Mapper
public interface EnrollmentConverter {

	EnrollmentResponse toResponse(Enrollment enrollment);

}
