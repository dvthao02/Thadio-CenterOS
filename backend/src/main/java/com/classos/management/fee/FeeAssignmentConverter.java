package com.classos.management.fee;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface FeeAssignmentConverter {

	@Mapping(target = "amount", expression = "java(com.classos.management.fee.FeeAmount.format(assignment.getAmount()))")
	FeeAssignmentResponse toResponse(FeeAssignment assignment);

}
