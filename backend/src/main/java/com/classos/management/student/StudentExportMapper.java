package com.classos.management.student;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Truy vấn chỉ đọc gom mọi dữ liệu của MỘT học viên để xuất theo yêu cầu (quyền truy cập/di chuyển dữ liệu). Mỗi dòng là Map với khóa camelCase đặt ngay trong SQL;
 * tiền là chuỗi số nguyên đồng. SQL ở {@code mapper/tenant/StudentExportMapper.xml}. Cố ý KHÔNG xuất {@code check_in_code} (là bí mật dùng điểm danh, không phải dữ liệu của chủ thể).
 */
@Mapper
public interface StudentExportMapper {

	Optional<Map<String, Object>> student(@Param("studentId") UUID studentId);

	List<Map<String, Object>> guardians(@Param("studentId") UUID studentId);

	List<Map<String, Object>> enrollments(@Param("studentId") UUID studentId);

	List<Map<String, Object>> attendance(@Param("studentId") UUID studentId);

	List<Map<String, Object>> invoices(@Param("studentId") UUID studentId);

	List<Map<String, Object>> invoiceItems(@Param("studentId") UUID studentId);

	List<Map<String, Object>> payments(@Param("studentId") UUID studentId);

	List<Map<String, Object>> allocations(@Param("studentId") UUID studentId);

}
