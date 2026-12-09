package com.classos.management.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/InvoiceMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface InvoiceMapper {

	/** Khóa dòng học viên (FOR UPDATE): tạo/tính lại nháp của cùng một học viên xếp hàng nên không sinh hóa đơn trùng. Trả trạng thái học viên. */
	Optional<String> lockStudent(@Param("studentId") UUID studentId);

	Optional<Invoice> findLive(@Param("studentId") UUID studentId, @Param("periodStart") LocalDate periodStart);

	Optional<Invoice> findById(@Param("id") UUID id);

	List<InvoiceItem> listItems(@Param("invoiceId") UUID invoiceId);

	List<Invoice> list(@Param("studentId") UUID studentId, @Param("periodStart") LocalDate periodStart, @Param("status") InvoiceStatus status,
			@Param("paymentStatus") PaymentStatus paymentStatus, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("studentId") UUID studentId, @Param("periodStart") LocalDate periodStart, @Param("status") InvoiceStatus status,
			@Param("paymentStatus") PaymentStatus paymentStatus);

	UUID insert(@Param("studentId") UUID studentId, @Param("periodStart") LocalDate periodStart, @Param("createdBy") UUID createdBy);

	int deleteItems(@Param("invoiceId") UUID invoiceId);

	int insertItem(@Param("invoiceId") UUID invoiceId, @Param("sortOrder") int sortOrder, @Param("line") InvoiceCalculator.Line line);

	/** Cập nhật tổng của nháp (chỉ khi còn DRAFT). */
	int updateDraftTotal(@Param("id") UUID id, @Param("total") BigDecimal total);

	int discardDraft(@Param("id") UUID id, @Param("reason") String reason);

	int issue(@Param("id") UUID id, @Param("number") String number, @Param("issuedBy") UUID issuedBy, @Param("version") long version);

	/** Cấp số tiếp theo của năm; khóa dòng bộ đếm tới hết transaction nên các lần phát hành xếp hàng và không hở số. */
	int nextInvoiceNumber(@Param("year") int year);

	int voidIssued(@Param("id") UUID id, @Param("reason") String reason);

	UUID insertAdjustment(@Param("invoiceId") UUID invoiceId, @Param("amount") BigDecimal amount, @Param("reason") String reason, @Param("createdBy") UUID createdBy);

	/** Tăng version của hóa đơn đã phát hành sau điều chỉnh để client phát hiện thay đổi. */
	int touch(@Param("id") UUID id);

	List<InvoiceAdjustment> listAdjustments(@Param("invoiceId") UUID invoiceId);

	/** Hóa đơn chưa hủy của kỳ (lọc theo lớp nếu có dòng của lớp đó), kèm lần báo phí gần nhất. */
	List<Invoice> collection(@Param("periodStart") LocalDate periodStart, @Param("classId") UUID classId, @Param("limit") int limit);

	/** Khóa học viên của các hóa đơn theo thứ tự id, trước khi cấp số, để phát hành hàng loạt không khóa chéo với thao tác khác. */
	List<UUID> lockStudentsOfInvoices(@Param("invoiceIds") List<UUID> invoiceIds);

	OffsetDateTime insertNotice(@Param("invoiceId") UUID invoiceId, @Param("notedBy") UUID notedBy);

	List<UUID> candidateStudents(@Param("periodStart") LocalDate periodStart, @Param("periodEnd") LocalDate periodEnd, @Param("classId") UUID classId);

	List<EnrollmentFact> enrollmentFacts(@Param("studentId") UUID studentId, @Param("periodStart") LocalDate periodStart,
			@Param("periodEnd") LocalDate periodEnd);

	List<PolicyFact> policyFacts(@Param("studentId") UUID studentId, @Param("periodStart") LocalDate periodStart, @Param("periodEnd") LocalDate periodEnd,
			@Param("zone") String zone);

	List<SessionFact> sessionFacts(@Param("studentId") UUID studentId, @Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to,
			@Param("zone") String zone);

	/** Số buổi SCHEDULED đã tới ngày học (không muộn hơn {@code today}) của các ghi danh có hiệu lực vào ngày học, trong khoảng thời gian. */
	int countUnclosedSessions(@Param("studentId") UUID studentId, @Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to,
			@Param("zone") String zone, @Param("today") LocalDate today);

}
