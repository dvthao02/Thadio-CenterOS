package com.classos.management.dataimport;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.identity.access.Permission;
import com.classos.management.dataimport.StudentImportResponse.Counts;
import com.classos.management.dataimport.StudentImportResponse.RowResult;
import com.classos.management.enrollment.CreateEnrollmentRequest;
import com.classos.management.enrollment.EnrollmentService;
import com.classos.management.guardian.CreateGuardianRequest;
import com.classos.management.guardian.GuardianLinkService;
import com.classos.management.guardian.GuardianRelationship;
import com.classos.management.guardian.GuardianResponse;
import com.classos.management.guardian.GuardianService;
import com.classos.management.guardian.LinkGuardianRequest;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.CsvReader;
import com.classos.management.shared.CsvWriter;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.TenantAuditService;
import com.classos.management.student.CreateStudentRequest;
import com.classos.management.student.StudentResponse;
import com.classos.management.student.StudentService;

/**
 * Nhập hồ sơ học viên (kèm người giám hộ và ghi danh lớp) từ CSV. Xem trước không ghi gì; nhập thật chạy trong MỘT transaction nên hoặc tạo hết hoặc không
 * tạo gì. Gọi lại với cùng tệp là idempotent: học viên trùng bị bỏ qua. Trùng học viên = cùng họ tên (không phân biệt hoa thường) và cùng ngày sinh; nếu tệp
 * không có ngày sinh thì cùng họ tên và cùng số điện thoại. Người giám hộ sẵn có được tái sử dụng khi trùng số điện thoại hoặc email.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StudentImportService {

	static final int MAX_BYTES = 1_048_576;
	static final int MAX_ROWS = 2000;

	private static final Pattern EMAIL = Pattern.compile("^[^@\\s,;]+@[^@\\s,;]+\\.[^@\\s,;]+$");
	private static final List<DateTimeFormatter> DATE_FORMATS = List.of(DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT),
			DateTimeFormatter.ofPattern("d-M-uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT));

	private enum Column {
		FULL_NAME("hovaten", "hoten", "tenhocvien", "hocvien", "fullname", "name", "ten"),
		BIRTH_DATE("ngaysinh", "birthdate", "dob"),
		PHONE("sodienthoai", "sdt", "dienthoai", "phone", "sdthocvien"),
		EMAIL("email", "emailhocvien"),
		NOTE("ghichu", "note"),
		GUARDIAN_NAME("tennguoigiamho", "nguoigiamho", "phuhuynh", "tenphuhuynh", "guardianname", "guardian"),
		GUARDIAN_PHONE("sdtnguoigiamho", "sdtphuhuynh", "sodienthoainguoigiamho", "sodienthoaiphuhuynh", "dienthoaiphuhuynh", "guardianphone"),
		GUARDIAN_EMAIL("emailnguoigiamho", "emailphuhuynh", "guardianemail"),
		RELATIONSHIP("quanhe", "moiquanhe", "relationship"),
		CLASS_NAME("lop", "tenlop", "lophoc", "class", "classname"),
		ENROLL_FROM("ngaybatdau", "ngayghidanh", "ngayvaolop", "enrollfrom", "startdate");

		final Set<String> aliases;

		Column(String... aliases) {
			this.aliases = Set.of(aliases);
		}
	}

	private static final List<String> TEMPLATE_HEADER = List.of("Họ và tên", "Ngày sinh", "Số điện thoại", "Email", "Ghi chú", "Tên người giám hộ",
			"SĐT người giám hộ", "Email người giám hộ", "Quan hệ", "Lớp", "Ngày bắt đầu");

	private record Parsed(int number, String fullName, LocalDate birthDate, String phone, String email, String note, String guardianName, String guardianPhone,
			String guardianEmail, GuardianRelationship relationship, String className, UUID classId, LocalDate enrollFrom, List<String> errors) {
	}

	private record Plan(List<Parsed> rows, List<RowResult> results, List<String> ignoredColumns, int ok, int duplicates, int errors, Counts counts) {
	}

	private final ImportLookupMapper lookup;
	private final StudentService studentService;
	private final GuardianService guardianService;
	private final GuardianLinkService guardianLinkService;
	private final EnrollmentService enrollmentService;
	private final TenantAuditService audit;
	private final BusinessCalendar calendar;

	StudentImportService(ImportLookupMapper lookup, StudentService studentService, GuardianService guardianService, GuardianLinkService guardianLinkService,
			EnrollmentService enrollmentService, TenantAuditService audit, BusinessCalendar calendar) {
		this.lookup = lookup;
		this.studentService = studentService;
		this.guardianService = guardianService;
		this.guardianLinkService = guardianLinkService;
		this.enrollmentService = enrollmentService;
		this.audit = audit;
		this.calendar = calendar;
	}

	public byte[] template() {
		CsvWriter writer = new CsvWriter().row(TEMPLATE_HEADER);
		writer.row(List.of("Nguyễn Văn A", "15/03/2012", "", "", "Học viên mẫu (xóa dòng này)", "Nguyễn Thị B", "0900000001", "", "Mẹ", "Toán 9", ""));
		writer.row(List.of("Trần Thị C", "02/09/2013", "", "", "", "Trần Văn D", "0900000002", "", "Bố", "", ""));
		return writer.toBytes();
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public StudentImportResponse preview(AccessContext access, byte[] content) {
		Plan plan = plan(access, content);
		return response(plan, false, plan.counts());
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public StudentImportResponse commit(AccessContext access, byte[] content, boolean skipInvalid) {
		lookup.lockImports();
		Plan plan = plan(access, content);
		if (plan.errors() > 0 && !skipInvalid) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tệp có " + plan.errors() + " dòng lỗi nên chưa nhập gì. Hãy sửa tệp, hoặc chọn bỏ qua dòng lỗi.");
		}
		studentService.requireCapacity(access, plan.ok());
		Map<String, UUID> newGuardians = new HashMap<>();
		Map<String, UUID> existingGuardians = existingGuardianIndex();
		int students = 0;
		int guardians = 0;
		int links = 0;
		int enrollments = 0;
		for (int i = 0; i < plan.rows().size(); i++) {
			Parsed row = plan.rows().get(i);
			if (!"OK".equals(plan.results().get(i).status())) {
				continue;
			}
			StudentResponse student = studentService.createWithoutCapacityCheck(new CreateStudentRequest(row.fullName(), row.birthDate(), row.phone(), row.email(), row.note()));
			students++;
			if (row.guardianName() != null) {
				String key = guardianKey(row);
				UUID guardianId = findExistingGuardian(existingGuardians, row);
				if (guardianId == null) {
					guardianId = newGuardians.get(key);
				}
				if (guardianId == null) {
					GuardianResponse created = guardianService.create(new CreateGuardianRequest(row.guardianName(), row.guardianPhone(), row.guardianEmail()));
					guardianId = created.id();
					newGuardians.put(key, guardianId);
					guardians++;
				}
				guardianLinkService.link(access, student.id(), guardianId, new LinkGuardianRequest(row.relationship(), true));
				links++;
			}
			if (row.classId() != null) {
				enrollmentService.enroll(access, row.classId(), new CreateEnrollmentRequest(student.id(), row.enrollFrom()));
				enrollments++;
			}
		}
		Counts created = new Counts(students, guardians, links, enrollments);
		audit.record(access.userId(), "student.imported", "student_import", UUID.randomUUID(), null,
				"students=" + students + ",guardians=" + guardians + ",links=" + links + ",enrollments=" + enrollments + ",duplicates=" + plan.duplicates()
						+ ",errors=" + plan.errors(),
				null);
		return response(plan, true, created);
	}

	// ---------- Phân tích và đối chiếu ----------

	private Plan plan(AccessContext access, byte[] content) {
		if (!OrganizationScope.covers(access)) {
			throw new ApiException(ErrorCode.ACCESS_DENIED, "Chỉ người có phạm vi toàn tổ chức mới nhập dữ liệu hàng loạt được.");
		}
		if (content == null || content.length == 0) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Chưa có nội dung tệp CSV.");
		}
		if (content.length > MAX_BYTES) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tệp quá lớn (tối đa 1 MB). Hãy chia nhỏ tệp.");
		}
		CsvReader.Table table = CsvReader.read(content, MAX_ROWS);
		Map<Column, Integer> columns = new HashMap<>();
		List<String> ignored = new ArrayList<>();
		for (int i = 0; i < table.header().size(); i++) {
			String name = table.header().get(i);
			Column column = columnFor(name);
			if (column == null) {
				if (!name.isBlank()) {
					ignored.add(name);
				}
			}
			else if (columns.putIfAbsent(column, i) != null) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, "Cột \"" + name + "\" bị lặp trong dòng tiêu đề.");
			}
		}
		if (!columns.containsKey(Column.FULL_NAME)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Thiếu cột \"Họ và tên\" trong dòng tiêu đề. Hãy dùng tệp mẫu.");
		}
		boolean usesGuardians = columns.containsKey(Column.GUARDIAN_NAME);
		boolean usesClasses = columns.containsKey(Column.CLASS_NAME);
		if (usesGuardians && !access.has(Permission.GUARDIAN_MANAGE)) {
			throw new ApiException(ErrorCode.ACCESS_DENIED, "Bạn không có quyền quản lý người giám hộ nên không nhập cột người giám hộ được.");
		}
		if (usesClasses && !access.has(Permission.ENROLLMENT_MANAGE)) {
			throw new ApiException(ErrorCode.ACCESS_DENIED, "Bạn không có quyền ghi danh nên không nhập cột lớp được.");
		}

		Set<String> existingStudents = new HashSet<>();
		for (ImportLookupMapper.StudentKey s : lookup.activeStudents()) {
			existingStudents.add(studentKey(s.fullName, s.birthDate, normalizePhone(s.phone)));
		}
		Map<String, UUID> existingGuardians = existingGuardianIndex();
		Map<String, ImportLookupMapper.ClassKey> classes = new HashMap<>();
		Set<String> ambiguousClasses = new HashSet<>();
		for (ImportLookupMapper.ClassKey c : lookup.openClasses()) {
			if (classes.putIfAbsent(c.name.strip().toLowerCase(Locale.ROOT), c) != null) {
				ambiguousClasses.add(c.name.strip().toLowerCase(Locale.ROOT));
			}
		}

		LocalDate today = calendar.today();
		Set<String> seenInFile = new HashSet<>();
		Set<String> guardiansInFile = new HashSet<>();
		List<Parsed> rows = new ArrayList<>();
		List<RowResult> results = new ArrayList<>();
		int ok = 0;
		int duplicates = 0;
		int errors = 0;
		int newGuardianCount = 0;
		int links = 0;
		int enrollments = 0;
		for (CsvReader.Row raw : table.rows()) {
			List<String> errorsOfRow = new ArrayList<>();
			String fullName = text(raw, columns, Column.FULL_NAME);
			if (fullName == null) {
				errorsOfRow.add("Thiếu họ tên.");
			}
			else if (fullName.length() > 150) {
				errorsOfRow.add("Họ tên quá dài (tối đa 150 ký tự).");
			}
			LocalDate birthDate = date(raw, columns, Column.BIRTH_DATE, "Ngày sinh", errorsOfRow);
			if (birthDate != null && (!birthDate.isBefore(today) || birthDate.isBefore(LocalDate.of(1900, 1, 1)))) {
				errorsOfRow.add("Ngày sinh phải ở quá khứ và từ năm 1900.");
				birthDate = null;
			}
			String phone = phone(raw, columns, Column.PHONE, "Số điện thoại", errorsOfRow);
			String email = email(raw, columns, Column.EMAIL, "Email", errorsOfRow);
			String note = text(raw, columns, Column.NOTE);
			if (note != null && note.length() > 1000) {
				errorsOfRow.add("Ghi chú quá dài (tối đa 1000 ký tự).");
			}
			String guardianName = text(raw, columns, Column.GUARDIAN_NAME);
			String guardianPhone = phone(raw, columns, Column.GUARDIAN_PHONE, "SĐT người giám hộ", errorsOfRow);
			String guardianEmail = email(raw, columns, Column.GUARDIAN_EMAIL, "Email người giám hộ", errorsOfRow);
			String relationshipText = text(raw, columns, Column.RELATIONSHIP);
			GuardianRelationship relationship = GuardianRelationship.OTHER;
			if (guardianName == null && (guardianPhone != null || guardianEmail != null || relationshipText != null)) {
				errorsOfRow.add("Có thông tin người giám hộ nhưng thiếu tên người giám hộ.");
			}
			if (guardianName != null && guardianName.length() > 150) {
				errorsOfRow.add("Tên người giám hộ quá dài (tối đa 150 ký tự).");
			}
			if (relationshipText != null) {
				relationship = relationship(relationshipText);
				if (relationship == null) {
					errorsOfRow.add("Quan hệ \"" + relationshipText + "\" không hợp lệ (Bố/Cha, Mẹ, Ông/Bà, Anh/Chị, Họ hàng, Khác).");
					relationship = GuardianRelationship.OTHER;
				}
			}
			String className = text(raw, columns, Column.CLASS_NAME);
			UUID classId = null;
			if (className != null) {
				String key = className.strip().toLowerCase(Locale.ROOT);
				ImportLookupMapper.ClassKey found = classes.get(key);
				if (found == null) {
					errorsOfRow.add("Không tìm thấy lớp \"" + className + "\" (hoặc lớp đã lưu trữ).");
				}
				else if (ambiguousClasses.contains(key)) {
					errorsOfRow.add("Có nhiều lớp trùng tên \"" + className + "\"; hãy đổi tên lớp cho khác nhau trước khi nhập.");
				}
				else if (!"DRAFT".equals(found.status) && !"ACTIVE".equals(found.status)) {
					errorsOfRow.add("Lớp \"" + className + "\" ở trạng thái " + found.status + " nên không nhận ghi danh mới.");
				}
				else {
					classId = found.id;
				}
			}
			LocalDate enrollFrom = date(raw, columns, Column.ENROLL_FROM, "Ngày bắt đầu", errorsOfRow);
			if (enrollFrom != null && className == null) {
				errorsOfRow.add("Có ngày bắt đầu nhưng không có lớp.");
			}

			Parsed parsed = new Parsed(raw.number(), fullName, birthDate, phone, email, note, guardianName, guardianPhone, guardianEmail, relationship, className,
					classId, enrollFrom, errorsOfRow);
			rows.add(parsed);
			String guardianLabel = null;
			if (!errorsOfRow.isEmpty()) {
				errors++;
				results.add(new RowResult(raw.number(), "ERROR", fullName, errorsOfRow, null, className));
				continue;
			}
			String studentKey = studentKey(fullName, birthDate, phone);
			if (existingStudents.contains(studentKey)) {
				duplicates++;
				results.add(new RowResult(raw.number(), "DUPLICATE", fullName, List.of("Đã có học viên trùng họ tên và " + (birthDate != null ? "ngày sinh" : "số điện thoại")
						+ ", bỏ qua."), null, className));
				continue;
			}
			if (!seenInFile.add(studentKey)) {
				duplicates++;
				results.add(new RowResult(raw.number(), "DUPLICATE", fullName, List.of("Trùng với một dòng phía trên trong tệp, bỏ qua."), null, className));
				continue;
			}
			ok++;
			if (guardianName != null) {
				String gKey = guardianKey(parsed);
				boolean existing = findExistingGuardian(existingGuardians, parsed) != null;
				guardianLabel = existing ? "EXISTING" : "NEW";
				if (!existing && guardiansInFile.add(gKey)) {
					newGuardianCount++;
				}
				links++;
			}
			if (classId != null) {
				enrollments++;
			}
			results.add(new RowResult(raw.number(), "OK", fullName, List.of(), guardianLabel, className));
		}
		return new Plan(rows, results, ignored, ok, duplicates, errors, new Counts(ok, newGuardianCount, links, enrollments));
	}

	private StudentImportResponse response(Plan plan, boolean committed, Counts counts) {
		return new StudentImportResponse(committed, plan.rows().size(), plan.ok(), plan.duplicates(), plan.errors(), counts, plan.ignoredColumns(), plan.results());
	}

	private Map<String, UUID> existingGuardianIndex() {
		Map<String, UUID> index = new HashMap<>();
		for (ImportLookupMapper.GuardianKey g : lookup.activeGuardians()) {
			String phone = normalizePhone(g.phone);
			if (phone != null) {
				index.putIfAbsent("p:" + phone, g.id);
			}
			if (g.email != null && !g.email.isBlank()) {
				index.putIfAbsent("e:" + g.email.strip().toLowerCase(Locale.ROOT), g.id);
			}
		}
		return index;
	}

	/** Khóa gom người giám hộ trong phạm vi tệp (anh chị em cùng một phụ huynh): ưu tiên SĐT, rồi email, cuối cùng là tên. */
	private static String guardianKey(Parsed row) {
		if (row.guardianPhone() != null) {
			return "p:" + row.guardianPhone();
		}
		if (row.guardianEmail() != null) {
			return "e:" + row.guardianEmail().toLowerCase(Locale.ROOT);
		}
		return "n:" + row.guardianName().strip().toLowerCase(Locale.ROOT);
	}

	/** Người giám hộ ACTIVE sẵn có khớp theo SĐT, nếu không thì theo email. Tên không đủ để coi là cùng một người. */
	private static UUID findExistingGuardian(Map<String, UUID> index, Parsed row) {
		UUID byPhone = row.guardianPhone() == null ? null : index.get("p:" + row.guardianPhone());
		if (byPhone != null) {
			return byPhone;
		}
		return row.guardianEmail() == null ? null : index.get("e:" + row.guardianEmail().toLowerCase(Locale.ROOT));
	}

	private static String studentKey(String fullName, LocalDate birthDate, String phone) {
		String name = fullName.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
		return birthDate != null ? name + "|" + birthDate : name + "|tel:" + (phone == null ? "" : phone);
	}

	// ---------- Đọc ô ----------

	private static Column columnFor(String header) {
		String normalized = normalizeHeader(header);
		for (Column column : Column.values()) {
			if (column.aliases.contains(normalized)) {
				return column;
			}
		}
		return null;
	}

	static String normalizeHeader(String text) {
		String decomposed = Normalizer.normalize(text.strip().toLowerCase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD);
		return decomposed.replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]", "");
	}

	private static String text(CsvReader.Row row, Map<Column, Integer> columns, Column column) {
		Integer index = columns.get(column);
		if (index == null || index >= row.cells().size()) {
			return null;
		}
		String value = row.cells().get(index).strip();
		return value.isEmpty() ? null : value;
	}

	private static LocalDate date(CsvReader.Row row, Map<Column, Integer> columns, Column column, String label, List<String> errors) {
		String value = text(row, columns, column);
		if (value == null) {
			return null;
		}
		for (DateTimeFormatter format : DATE_FORMATS) {
			try {
				return LocalDate.parse(value, format);
			}
			catch (DateTimeParseException ignored) {
				// thử định dạng kế tiếp
			}
		}
		errors.add(label + " \"" + value + "\" không đúng định dạng (dd/MM/yyyy hoặc yyyy-MM-dd).");
		return null;
	}

	private static String phone(CsvReader.Row row, Map<Column, Integer> columns, Column column, String label, List<String> errors) {
		String value = text(row, columns, column);
		if (value == null) {
			return null;
		}
		String normalized = normalizePhone(value);
		if (normalized == null || !normalized.matches("\\+?\\d{8,19}")) {
			errors.add(label + " \"" + value + "\" không hợp lệ (8-20 chữ số).");
			return null;
		}
		return normalized;
	}

	/** Bỏ khoảng trắng, dấu chấm, gạch, ngoặc; {@code +84} và {@code 84} đầu số quốc tế đổi về số 0 đầu. Excel làm mất số 0 đầu nên dãy 9 chữ số bắt đầu bằng 9/3/5/7/8 được thêm lại số 0. */
	static String normalizePhone(String value) {
		if (value == null) {
			return null;
		}
		String digits = value.replaceAll("[\\s.\\-()]", "");
		if (digits.isEmpty()) {
			return null;
		}
		if (digits.startsWith("+84")) {
			digits = "0" + digits.substring(3);
		}
		else if (digits.matches("84\\d{9}")) {
			digits = "0" + digits.substring(2);
		}
		else if (digits.matches("[35789]\\d{8}")) {
			digits = "0" + digits;
		}
		return digits;
	}

	private static String email(CsvReader.Row row, Map<Column, Integer> columns, Column column, String label, List<String> errors) {
		String value = text(row, columns, column);
		if (value == null) {
			return null;
		}
		if (value.length() > 254 || !EMAIL.matcher(value).matches()) {
			errors.add(label + " \"" + value + "\" không hợp lệ.");
			return null;
		}
		return value;
	}

	private static GuardianRelationship relationship(String value) {
		String raw = value.strip().toLowerCase(Locale.ROOT);
		return switch (raw) {
			case "bố", "cha", "ba", "tía", "father" -> GuardianRelationship.FATHER;
			case "mẹ", "má", "mạ", "me", "mother" -> GuardianRelationship.MOTHER;
			case "ông", "bà", "ông bà", "ông/bà", "grandparent" -> GuardianRelationship.GRANDPARENT;
			case "anh", "chị", "em", "anh chị", "anh/chị", "sibling" -> GuardianRelationship.SIBLING;
			case "họ hàng", "cô", "dì", "chú", "bác", "cậu", "mợ", "thím", "relative" -> GuardianRelationship.RELATIVE;
			case "khác", "other" -> GuardianRelationship.OTHER;
			default -> null;
		};
	}

}
