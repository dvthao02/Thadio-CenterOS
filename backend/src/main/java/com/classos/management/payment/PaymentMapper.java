package com.classos.management.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/PaymentMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface PaymentMapper {

	/** Khóa dòng học viên: ghi thu, hủy thu, phát hành/điều chỉnh/hủy hóa đơn của học viên đó xếp hàng. Trả trạng thái học viên. */
	Optional<String> lockStudent(@Param("studentId") UUID studentId);

	Optional<Payment> findByKey(@Param("key") String key);

	Optional<Payment> findById(@Param("id") UUID id);

	List<PaymentAllocation> listAllocations(@Param("paymentId") UUID paymentId);

	UUID insert(@Param("studentId") UUID studentId, @Param("amount") BigDecimal amount, @Param("method") PaymentMethod method,
			@Param("receivedOn") LocalDate receivedOn, @Param("note") String note, @Param("key") String key, @Param("recordedBy") UUID recordedBy);

	int insertAllocation(@Param("paymentId") UUID paymentId, @Param("invoiceId") UUID invoiceId, @Param("amount") BigDecimal amount);

	/** Hóa đơn đã phát hành còn phải thu của học viên, cũ nhất trước, đã khóa dòng. */
	List<OutstandingInvoice> lockOutstandingInvoices(@Param("studentId") UUID studentId);

	/** Một hóa đơn của học viên (bất kể trạng thái) kèm số còn phải thu, đã khóa dòng. Rỗng nếu không thuộc học viên. */
	Optional<OutstandingInvoice> lockInvoiceOfStudent(@Param("studentId") UUID studentId, @Param("invoiceId") UUID invoiceId);

	Optional<String> findInvoiceStatus(@Param("invoiceId") UUID invoiceId);

	int voidPayment(@Param("id") UUID id, @Param("reason") String reason, @Param("voidedBy") UUID voidedBy);

	List<Payment> list(@Param("studentId") UUID studentId, @Param("status") PaymentStatus status, @Param("from") LocalDate from, @Param("to") LocalDate to,
			@Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("studentId") UUID studentId, @Param("status") PaymentStatus status, @Param("from") LocalDate from, @Param("to") LocalDate to);

}
