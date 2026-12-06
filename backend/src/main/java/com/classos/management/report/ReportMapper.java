package com.classos.management.report;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/ReportMapper.xml}; chỉ đọc, tên bảng không qualify schema (ADR-019). */
@Mapper
public interface ReportMapper {

	List<ReceivableRow> receivables(@Param("studentId") UUID studentId, @Param("periodFrom") LocalDate periodFrom, @Param("periodTo") LocalDate periodTo,
			@Param("limit") int limit, @Param("offset") long offset);

	long countReceivables(@Param("studentId") UUID studentId, @Param("periodFrom") LocalDate periodFrom, @Param("periodTo") LocalDate periodTo);

	ReceivableTotals receivableTotals(@Param("studentId") UUID studentId, @Param("periodFrom") LocalDate periodFrom, @Param("periodTo") LocalDate periodTo);

	List<CollectionRow> collections(@Param("from") LocalDate from, @Param("to") LocalDate to);

	List<AttendanceSummaryRow> attendanceSummary(@Param("classId") UUID classId, @Param("studentId") UUID studentId, @Param("from") LocalDate from,
			@Param("to") LocalDate to, @Param("zone") String zone, @Param("limit") int limit, @Param("offset") long offset);

	long countAttendanceSummary(@Param("classId") UUID classId, @Param("studentId") UUID studentId, @Param("from") LocalDate from, @Param("to") LocalDate to,
			@Param("zone") String zone);

}
