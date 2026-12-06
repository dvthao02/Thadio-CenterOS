package com.classos.management.fee;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface FeePolicyConverter {

	@Mapping(target = "amount", expression = "java(com.classos.management.fee.FeeAmount.format(policy.getAmount()))")
	FeePolicyResponse toResponse(FeePolicy policy);

}
