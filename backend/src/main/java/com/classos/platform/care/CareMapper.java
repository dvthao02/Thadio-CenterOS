package com.classos.platform.care;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CareMapper {

	UUID insert(@Param("tenantId") UUID tenantId, @Param("body") String body, @Param("followUpOn") LocalDate followUpOn,
			@Param("createdBy") UUID createdBy);

	Optional<CareNote> findById(@Param("id") UUID id);

	List<CareNote> byTenant(@Param("tenantId") UUID tenantId, @Param("limit") int limit);

	List<CareNote> due(@Param("today") LocalDate today, @Param("limit") int limit);

	long countDue(@Param("today") LocalDate today);

	int markDone(@Param("id") UUID id, @Param("doneBy") UUID doneBy);

	long countActiveMembers(@Param("tenantId") UUID tenantId);

	/** Trung tâm ACTIVE, mới nhất trước. */
	List<CustomerRow> activeCustomers(@Param("limit") int limit);

	OffsetDateTime lastMemberSignIn(@Param("tenantId") UUID tenantId);

}
