package com.classos.platform.provisioning;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Nhịp sống của worker. SQL nằm ở {@code mapper/platform/WorkerHeartbeatMapper.xml}. */
@Mapper
public interface WorkerHeartbeatMapper {

	String PROVISION_WORKER = "provision-worker";

	Optional<WorkerHeartbeat> find(@Param("name") String name);

	int insertIfAbsent(@Param("name") String name, @Param("now") OffsetDateTime now);

	int setStarted(@Param("name") String name, @Param("now") OffsetDateTime now);

	int beat(@Param("name") String name, @Param("now") OffsetDateTime now);

	default void recordStart(String name, OffsetDateTime now) {
		insertIfAbsent(name, now);
		setStarted(name, now);
	}

}
