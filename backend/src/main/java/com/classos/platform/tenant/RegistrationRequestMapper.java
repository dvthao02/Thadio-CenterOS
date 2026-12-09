package com.classos.platform.tenant;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
interface RegistrationRequestMapper {

	/** Số này đã có đăng ký đang chờ thì không thêm gì. */
	void insertIfNotPending(@Param("centerName") String centerName, @Param("contactName") String contactName, @Param("phone") String phone,
			@Param("email") String email, @Param("note") String note);

	List<RegistrationRequestRow> list(@Param("status") String status, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") String status);

	Optional<RegistrationRequestRow> find(@Param("id") UUID id);

	/** Trả 0 khi đăng ký không còn chờ duyệt. */
	int approve(@Param("id") UUID id, @Param("tenantId") UUID tenantId, @Param("decidedBy") UUID decidedBy);

	int reject(@Param("id") UUID id, @Param("reason") String reason, @Param("decidedBy") UUID decidedBy);

}
