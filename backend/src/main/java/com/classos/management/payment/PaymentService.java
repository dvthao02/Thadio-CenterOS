package com.classos.management.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.identity.access.AccessContext;
import com.classos.management.fee.FeeAmount;
import com.classos.management.invoice.BillingPeriod;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.Paging;
import com.classos.management.shared.TenantAuditService;
import com.classos.management.shared.Texts;

/**
 * Ghi nhận thanh toán (AGENTS.md §5.4 bước 5-7, BR-009). Một khoản thu thuộc một học viên và được phân bổ ĐỦ vào các hóa đơn đã phát hành của chính
 * học viên đó trong cùng transaction; không thu vượt số còn phải thu (409), không ghi trùng nhờ Idempotency-Key (gửi lại cùng khóa trả bản ghi cũ).
 * Khóa dòng học viên để mọi thao tác tiền của một học viên xếp hàng (cùng thứ tự khóa với phát hành/điều chỉnh/hủy hóa đơn). Phiếu thu bất biến:
 * sai sót được xử lý bằng hủy phiếu có lý do + audit; số đã thu và trạng thái UNPAID/PARTIAL/PAID luôn suy ra từ các phiếu chưa hủy.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PaymentService {

	private static final String KEY_PATTERN = "^[A-Za-z0-9_.:-]{8,100}$";

	public record RecordResult(PaymentResponse payment, boolean created) {
	}

	private final PaymentMapper mapper;
	private final BusinessCalendar calendar;
	private final TenantAuditService audit;

	PaymentService(PaymentMapper mapper, BusinessCalendar calendar, TenantAuditService audit) {
		this.mapper = mapper;
		this.calendar = calendar;
		this.audit = audit;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<PaymentSummaryResponse> list(AccessContext access, UUID studentId, PaymentStatus status, LocalDate from, LocalDate to, int page, int size) {
		Paging.validate(page, size);
		if (from != null && to != null && to.isBefore(from)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Khoảng ngày không hợp lệ: to phải không trước from.");
		}
		if (!OrganizationScope.covers(access)) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		List<PaymentSummaryResponse> items = mapper.list(studentId, status, from, to, size, Paging.offset(page, size)).stream().map(PaymentService::summary).toList();
		return new PageResponse<>(items, page, size, mapper.count(studentId, status, from, to));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PaymentResponse get(AccessContext access, UUID id) {
		return detail(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public RecordResult record(AccessContext access, String idempotencyKey, RecordPaymentRequest request) {
		requireScope(access);
		if (idempotencyKey == null || !idempotencyKey.matches(KEY_PATTERN)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Header Idempotency-Key bắt buộc, 8-100 ký tự gồm chữ, số, '_', '.', ':' hoặc '-'.");
		}
		BigDecimal amount = FeeAmount.parse(request.amount());
		LocalDate today = calendar.today();
		LocalDate receivedOn = request.receivedOn() != null ? request.receivedOn() : today;
		if (receivedOn.isAfter(today)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Ngày thu không được ở tương lai.");
		}
		mapper.lockStudent(request.studentId()).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy học viên."));
		Payment existing = mapper.findByKey(idempotencyKey).orElse(null);
		if (existing != null) {
			if (!existing.getStudentId().equals(request.studentId()) || existing.getAmount().compareTo(amount) != 0 || existing.getMethod() != request.method()) {
				throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REUSED, "Idempotency-Key này đã được dùng cho một khoản thu khác (khác học viên, số tiền hoặc hình thức).");
			}
			return new RecordResult(detail(existing), false);
		}
		List<Planned> plan = request.allocations() == null || request.allocations().isEmpty() ? autoAllocate(request.studentId(), amount)
				: explicitAllocate(request.studentId(), amount, request.allocations());
		UUID id;
		try {
			id = mapper.insert(request.studentId(), amount, request.method(), receivedOn, Texts.blankToNull(request.note()), idempotencyKey, access.userId());
		}
		catch (DuplicateKeyException e) {
			throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REUSED, "Idempotency-Key này đã được dùng cho một khoản thu khác (khác học viên, số tiền hoặc hình thức).");
		}
		for (Planned planned : plan) {
			mapper.insertAllocation(id, planned.invoiceId(), planned.amount());
		}
		audit.record(access.userId(), "payment.recorded", "payment", id, null, FeeAmount.format(amount) + ":" + request.method(), null);
		return new RecordResult(detail(mapper.findById(id).orElseThrow()), true);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public PaymentResponse voidPayment(AccessContext access, UUID id, VoidPaymentRequest request) {
		String reason = Texts.blankToNull(request.reason());
		if (reason == null) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Hủy phiếu thu bắt buộc có lý do.");
		}
		Payment payment = find(access, id);
		mapper.lockStudent(payment.getStudentId());
		if (mapper.voidPayment(id, reason, access.userId()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Phiếu thu đã được hủy trước đó.");
		}
		audit.record(access.userId(), "payment.voided", "payment", id, FeeAmount.format(payment.getAmount()), "VOID", reason);
		return detail(mapper.findById(id).orElseThrow());
	}

	private record Planned(UUID invoiceId, BigDecimal amount) {
	}

	/** Cũ nhất trước (kỳ rồi số hóa đơn); thừa tiền so với tổng còn phải thu thì từ chối thay vì giữ "tiền lơ lửng". */
	private List<Planned> autoAllocate(UUID studentId, BigDecimal amount) {
		List<Planned> plan = new ArrayList<>();
		BigDecimal remaining = amount;
		BigDecimal outstandingTotal = BigDecimal.ZERO;
		for (OutstandingInvoice invoice : mapper.lockOutstandingInvoices(studentId)) {
			outstandingTotal = outstandingTotal.add(invoice.getOutstanding());
			if (remaining.signum() > 0) {
				BigDecimal take = remaining.min(invoice.getOutstanding());
				plan.add(new Planned(invoice.getId(), take));
				remaining = remaining.subtract(take);
			}
		}
		if (remaining.signum() > 0) {
			throw new ApiException(ErrorCode.PAYMENT_EXCEEDS_OUTSTANDING,
					"Số tiền " + FeeAmount.format(amount) + " vượt tổng số còn phải thu của học viên (" + FeeAmount.format(outstandingTotal) + ").");
		}
		return plan;
	}

	private List<Planned> explicitAllocate(UUID studentId, BigDecimal amount, List<AllocationRequest> requested) {
		Set<UUID> seen = new HashSet<>();
		List<Planned> plan = new ArrayList<>();
		BigDecimal sum = BigDecimal.ZERO;
		for (AllocationRequest allocation : requested) {
			if (!seen.add(allocation.invoiceId())) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, "Một hóa đơn chỉ xuất hiện một lần trong phân bổ.");
			}
			BigDecimal part = FeeAmount.parse(allocation.amount());
			OutstandingInvoice invoice = mapper.lockInvoiceOfStudent(studentId, allocation.invoiceId())
					.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy hóa đơn " + allocation.invoiceId() + " của học viên."));
			if (invoice.getOutstanding().signum() <= 0) {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hóa đơn " + allocation.invoiceId() + " không còn khoản phải thu (chưa phát hành, đã hủy hoặc đã thu đủ).");
			}
			if (part.compareTo(invoice.getOutstanding()) > 0) {
				throw new ApiException(ErrorCode.PAYMENT_EXCEEDS_OUTSTANDING,
						"Phân bổ " + FeeAmount.format(part) + " vượt số còn phải thu " + FeeAmount.format(invoice.getOutstanding()) + " của hóa đơn " + invoice.getInvoiceNumber() + ".");
			}
			plan.add(new Planned(invoice.getId(), part));
			sum = sum.add(part);
		}
		if (sum.compareTo(amount) != 0) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tổng phân bổ (" + FeeAmount.format(sum) + ") phải bằng số tiền thu (" + FeeAmount.format(amount) + ").");
		}
		return plan;
	}

	private PaymentResponse detail(Payment payment) {
		List<PaymentAllocationResponse> allocations = mapper.listAllocations(payment.getId()).stream()
				.map(item -> new PaymentAllocationResponse(item.getInvoiceId(), item.getInvoiceNumber(), BillingPeriod.of(item.getPeriodStart()).toString(),
						FeeAmount.format(item.getAmount())))
				.toList();
		return new PaymentResponse(payment.getId(), payment.getStudentId(), payment.getStudentName(), FeeAmount.format(payment.getAmount()), payment.getCurrency(),
				payment.getMethod(), payment.getReceivedOn(), payment.getNote(), payment.getStatus(), payment.getRecordedBy(), payment.getRecordedAt(),
				payment.getVoidedAt(), payment.getVoidReason(), payment.getVersion(), allocations);
	}

	private static PaymentSummaryResponse summary(Payment payment) {
		return new PaymentSummaryResponse(payment.getId(), payment.getStudentId(), payment.getStudentName(), FeeAmount.format(payment.getAmount()), payment.getCurrency(),
				payment.getMethod(), payment.getReceivedOn(), payment.getStatus(), payment.getRecordedAt(), payment.getVersion());
	}

	private Payment find(AccessContext access, UUID id) {
		requireScope(access);
		return mapper.findById(id).orElseThrow(PaymentService::notFound);
	}

	private static void requireScope(AccessContext access) {
		if (!OrganizationScope.covers(access)) {
			throw notFound();
		}
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy phiếu thu.");
	}

}
