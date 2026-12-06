package com.classos.management.branch;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn bảng {@code branches} của tenant hiện tại. SQL ở {@code mapper/tenant/BranchMapper.xml}; tên bảng không qualify schema. */
@Mapper
public interface BranchMapper {

	List<Branch> list();

	Optional<Branch> findById(@Param("id") UUID id);

	/** Khóa lạc quan: chỉ cập nhật nếu {@code version} khớp. Trả 0 nếu không khớp hoặc không tồn tại. */
	int rename(@Param("id") UUID id, @Param("name") String name, @Param("version") long version);

}
