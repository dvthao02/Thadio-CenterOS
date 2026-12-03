package com.classos.platform.audit;

import org.apache.ibatis.annotations.Mapper;

/** Chỉ có thao tác thêm: nhật ký audit không bao giờ sửa hay xóa. SQL ở {@code mapper/platform/AuditMapper.xml}. */
@Mapper
public interface AuditMapper {

	int insert(AuditEvent event);

}
