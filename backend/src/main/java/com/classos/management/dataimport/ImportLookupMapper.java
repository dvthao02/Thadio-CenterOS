package com.classos.management.dataimport;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Tra cứu chỉ đọc để đối chiếu tệp nhập với dữ liệu đã có (một lần cho cả tệp, không truy vấn theo từng dòng). SQL ở {@code mapper/tenant/ImportLookupMapper.xml}. */
@Mapper
public interface ImportLookupMapper {

	class StudentKey {
		public String fullName;
		public LocalDate birthDate;
		public String phone;
	}

	class GuardianKey {
		public UUID id;
		public String phone;
		public String email;
	}

	class ClassKey {
		public UUID id;
		public String name;
		public String status;
	}

	List<StudentKey> activeStudents();

	List<GuardianKey> activeGuardians();

	/** Lớp chưa lưu trữ (kể cả lớp không nhận ghi danh để báo lỗi rõ ràng). */
	List<ClassKey> openClasses();

	/** Khóa tư vấn theo schema hiện tại: hai lần nhập đồng thời vào cùng tổ chức xếp hàng nhau. */
	int lockImports();

}
