package com.classos.management.probe;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Mapper tenant CHỈ có trong test: kiểm chứng cơ chế tenant context trước khi có mapper nghiệp vụ thật (TASK-014). */
@Mapper
public interface TenantProbeMapper {

	List<String> branchNames();

	Optional<String> branchName(@Param("id") UUID id);

	int insertBranch(@Param("id") UUID id, @Param("name") String name);

	String searchPath();

	String currentUser();

	int backendPid();

}
