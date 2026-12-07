package com.classos.learning;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.classos.learning.LearningRows.AdjustmentRow;
import com.classos.learning.LearningRows.AllocationRow;
import com.classos.learning.LearningRows.AttendanceRow;
import com.classos.learning.LearningRows.Child;
import com.classos.learning.LearningRows.ClassRow;
import com.classos.learning.LearningRows.BankAccountRow;
import com.classos.learning.LearningRows.InvoiceRow;
import com.classos.learning.LearningRows.ItemRow;
import com.classos.learning.LearningRows.PaymentRow;
import com.classos.learning.LearningRows.SessionRow;

/**
 * Chỉ đọc. Mọi truy vấn theo học viên đều đã được gọi sau {@link #isLinked}; riêng danh sách con tự lọc theo tài khoản.
 * SQL ở {@code mapper/tenant/LearningMapper.xml}.
 */
@Mapper
public interface LearningMapper {

	/** Người giám hộ ACTIVE gắn với tài khoản này có liên kết ACTIVE tới học viên (BR-010). */
	boolean isLinked(@Param("userId") UUID userId, @Param("studentId") UUID studentId);

	List<Child> children(@Param("userId") UUID userId);

	List<ClassRow> classesOf(@Param("studentId") UUID studentId);

	List<SessionRow> schedule(@Param("studentId") UUID studentId, @Param("from") LocalDate from, @Param("to") LocalDate to, @Param("zone") String zone);

	List<AttendanceRow> attendance(@Param("studentId") UUID studentId, @Param("from") LocalDate from, @Param("to") LocalDate to, @Param("zone") String zone);

	List<InvoiceRow> invoices(@Param("studentId") UUID studentId, @Param("limit") int limit);

	InvoiceRow invoice(@Param("studentId") UUID studentId, @Param("invoiceId") UUID invoiceId);

	/** Tài khoản nhận tiền của tổ chức (rỗng nếu chưa cấu hình). */
	BankAccountRow bankAccount();

	List<ItemRow> items(@Param("invoiceId") UUID invoiceId);

	List<AdjustmentRow> adjustments(@Param("invoiceId") UUID invoiceId);

	List<PaymentRow> payments(@Param("studentId") UUID studentId, @Param("limit") int limit);

	List<AllocationRow> allocations(@Param("paymentIds") List<UUID> paymentIds);

}
