package com.classos.management.schedule;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface ClassSessionConverter {

	@Mapping(target = "date", expression = "java(session.getStartsAt().atZoneSameInstant(com.classos.management.shared.BusinessCalendar.DEFAULT_ZONE).toLocalDate())")
	@Mapping(target = "startTime", expression = "java(session.getStartsAt().atZoneSameInstant(com.classos.management.shared.BusinessCalendar.DEFAULT_ZONE).toLocalTime())")
	@Mapping(target = "endTime", expression = "java(session.getEndsAt().atZoneSameInstant(com.classos.management.shared.BusinessCalendar.DEFAULT_ZONE).toLocalTime())")
	ClassSessionResponse toResponse(ClassSession session);

}
