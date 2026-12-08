package com.classos.platform.account;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Tra cứu tài khoản cho Admin Portal. SQL ở {@code mapper/platform/AccountDirectoryMapper.xml}. */
@Mapper
interface AccountDirectoryMapper {

	List<AccountRow> search(@Param("status") String status, @Param("text") String text, @Param("digits") String digits,
			@Param("now") OffsetDateTime now, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") String status, @Param("text") String text, @Param("digits") String digits);

	Optional<AccountRow> findById(@Param("id") UUID id, @Param("now") OffsetDateTime now);

	List<AccountMembershipRow> findMemberships(@Param("userId") UUID userId);

}
