package com.classos.management.attendance;

import org.mapstruct.Mapper;

@Mapper
public interface AttendanceConverter {

	AttendanceItemResponse toResponse(AttendanceItem item);

}
