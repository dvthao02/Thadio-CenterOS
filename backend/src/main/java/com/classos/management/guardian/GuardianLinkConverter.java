package com.classos.management.guardian;

import org.mapstruct.Mapper;

@Mapper
public interface GuardianLinkConverter {

	GuardianLinkResponse toResponse(GuardianLink link);

}
