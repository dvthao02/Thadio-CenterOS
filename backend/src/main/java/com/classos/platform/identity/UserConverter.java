package com.classos.platform.identity;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Chỉ có chiều entity → response (AGENTS.md §7): converter không nhận dữ liệu từ request để gán trường nhạy cảm. */
@Mapper
public interface UserConverter {

	@Mapping(source = "phoneE164", target = "phone")
	UserResponse toResponse(User user);

}
