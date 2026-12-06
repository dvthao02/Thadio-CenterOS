package com.classos.management.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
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
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.Paging;
import com.classos.management.shared.TenantAuditService;
import com.classos.management.shared.Texts;

/**
 * Hóa đơn NHÁP theo kỳ tháng (AGENTS.md §5.4 bước 2-3, BR-005/006/007). Mỗi học viên tối đa một hóa đơn "sống" (chưa hủy) mỗi kỳ: tạo lại cùng kỳ
 * là tính lại nháp hiện có (idempotent), không sinh bản trùng; khóa dòng học viên để hai yêu cầu đồng thời xếp hàng, và chỉ mục duy nhất ở DB là chốt
 * cuối. Hóa đơn đã phát hành không bị tính lại (phát hành/điều chỉnh thuộc TASK-021). Số tiền do {@link InvoiceCalculator} tính từ dữ kiện đã chốt;
 * client không gửi số tiền. Chỉ role phạm vi toàn tổ chức có quyền học phí dùng được; giáo viên không có quyền tài chính.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class InvoiceService {

	static final int MAX_BATCH_STUDENTS = 500;

	enum Outcome {
		CREATED, REFRESHED, SKIPPED_ISSUED, SKIPPED_EMPTY
	}

	public record DraftResult(InvoiceResponse invoice, boolean created) {
	}

	private final InvoiceMapper mapper;
	private final BusinessCalendar calendar;
	private final TenantAuditService audit;

	InvoiceService(InvoiceMapper mapper, BusinessCalendar calendar, TenantAuditService audit) {
		this.mapper = mapper;
		this.calendar = calendar;
		this.audit = audit;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<InvoiceSummaryResponse> list(AccessContext access, UUID studentId, String period, InvoiceStatus status, int page, int size) {
		Paging.validate(page, size);
		LocalDate periodStart = period == null || period.isBlank() ? null : BillingPeriod.parse(period).start();
		if (!OrganizationScope.covers(access)) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		List<InvoiceSummaryResponse> items = mapper.list(studentId, periodStart, status, size, Paging.offset(page, size)).stream().map(InvoiceAssembler::summary).toList();
		return new PageResponse<>(items, page, size, mapper.count(studentId, periodStart, status));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public InvoiceResponse get(AccessContext access, UUID id) {
		Invoice invoice = find(access, id);
		return InvoiceAssembler.detail(invoice, mapper.listItems(id), List.of());
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public DraftResult createOrRefresh(AccessContext access, CreateInvoiceDraftRequest request) {
		requireScope(access);
		BillingPeriod period = parsePeriod(request.period());
		try {
			Draft draft = process(access, request.studentId(), period, true);
			return switch (draft.outcome()) {
				case CREATED -> new DraftResult(draft.response(), true);
				case REFRESHED -> new DraftResult(draft.response(), false);
				case SKIPPED_ISSUED -> throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
						"Học viên đã có hóa đơn phát hành cho kỳ " + period + "; không tạo nháp mới được.");
				case SKIPPED_EMPTY -> throw new ApiException(ErrorCode.NOTHING_TO_BILL, "Không có khoản phí nào để lập hóa đơn cho học viên trong kỳ " + period + " (chưa có buổi đã chốt hoặc chưa gán chính sách học phí).");
			};
		}
		catch (DuplicateKeyException e) {
			// Chỉ mục duy nhất là chốt cuối nếu khóa học viên bị vượt qua; báo xung đột để client thử lại.
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hóa đơn của học viên trong kỳ này vừa được tạo bởi yêu cầu khác. Hãy thử lại.");
		}
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public BatchInvoiceDraftResponse createBatch(AccessContext access, BatchInvoiceDraftRequest request) {
		requireScope(access);
		BillingPeriod period = parsePeriod(request.period());
		List<UUID> students = mapper.candidateStudents(period.start(), period.end(), request.classId());
		if (students.size() > MAX_BATCH_STUDENTS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Có " + students.size() + " học viên trong kỳ; tối đa " + MAX_BATCH_STUDENTS + " mỗi lần. Hãy lọc theo lớp.");
		}
		int created = 0;
		int refreshed = 0;
		int skippedIssued = 0;
		int skippedEmpty = 0;
		try {
			for (UUID studentId : students) {
				switch (process(access, studentId, period, false).outcome()) {
					case CREATED -> created++;
					case REFRESHED -> refreshed++;
					case SKIPPED_ISSUED -> skippedIssued++;
					case SKIPPED_EMPTY -> skippedEmpty++;
				}
			}
		}
		catch (DuplicateKeyException e) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Một hóa đơn trong kỳ này vừa được tạo bởi yêu cầu khác. Hãy thử lại.");
		}
		return new BatchInvoiceDraftResponse(created, refreshed, skippedIssued, skippedEmpty);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public InvoiceResponse discard(AccessContext access, UUID id, DiscardInvoiceRequest request) {
		Invoice invoice = find(access, id);
		mapper.lockStudent(invoice.getStudentId());
		String reason = request == null ? null : Texts.blankToNull(request.reason());
		if (mapper.discardDraft(id, reason) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chỉ hủy được hóa đơn nháp; hóa đơn này đang ở trạng thái " + find(access, id).getStatus() + ".");
		}
		audit.record(access.userId(), "invoice.draft_discarded", "invoice", id, FeeAmount.format(invoice.getTotal()), "VOID", reason);
		return InvoiceAssembler.detail(find(access, id), mapper.listItems(id), List.of());
	}

	private record Draft(Outcome outcome, InvoiceResponse response) {
	}

	private Draft process(AccessContext access, UUID studentId, BillingPeriod period, boolean wantResponse) {
		mapper.lockStudent(studentId).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy học viên."));
		Invoice existing = mapper.findLive(studentId, period.start()).orElse(null);
		if (existing != null && existing.getStatus() != InvoiceStatus.DRAFT) {
			return new Draft(Outcome.SKIPPED_ISSUED, null);
		}
		InvoiceCalculator.Result result = calculate(studentId, period);
		if (existing == null && result.lines().isEmpty()) {
			return new Draft(Outcome.SKIPPED_EMPTY, null);
		}
		UUID id;
		Outcome outcome;
		BigDecimal before = null;
		if (existing == null) {
			id = mapper.insert(studentId, period.start(), access.userId());
			outcome = Outcome.CREATED;
		}
		else {
			id = existing.getId();
			before = existing.getTotal();
			mapper.deleteItems(id);
			outcome = Outcome.REFRESHED;
		}
		int order = 0;
		for (InvoiceCalculator.Line line : result.lines()) {
			mapper.insertItem(id, order++, line);
		}
		mapper.updateDraftTotal(id, result.total());
		boolean changed = outcome == Outcome.CREATED || before.compareTo(result.total()) != 0;
		if (changed) {
			audit.record(access.userId(), outcome == Outcome.CREATED ? "invoice.draft_created" : "invoice.draft_recalculated", "invoice", id,
					before == null ? null : FeeAmount.format(before), FeeAmount.format(result.total()), null);
		}
		InvoiceResponse response = null;
		if (wantResponse) {
			Invoice saved = mapper.findById(id).orElseThrow();
			response = InvoiceAssembler.detail(saved, mapper.listItems(id), result.warnings().stream().map(InvoiceAssembler::warning).toList());
		}
		return new Draft(outcome, response);
	}

	private InvoiceCalculator.Result calculate(UUID studentId, BillingPeriod period) {
		String zone = BusinessCalendar.DEFAULT_ZONE.getId();
		OffsetDateTime from = period.start().atStartOfDay(BusinessCalendar.DEFAULT_ZONE).toOffsetDateTime();
		OffsetDateTime to = period.end().plusDays(1).atStartOfDay(BusinessCalendar.DEFAULT_ZONE).toOffsetDateTime();
		List<EnrollmentFact> enrollments = mapper.enrollmentFacts(studentId, period.start(), period.end());
		List<PolicyFact> policies = mapper.policyFacts(studentId, period.start(), period.end());
		List<SessionFact> sessions = mapper.sessionFacts(studentId, from, to, zone);
		int unclosed = mapper.countUnclosedSessions(studentId, from, to, zone, calendar.today());
		return InvoiceCalculator.calculate(period, enrollments, policies, sessions, unclosed);
	}

	private BillingPeriod parsePeriod(String text) {
		BillingPeriod period = BillingPeriod.parse(text);
		if (period.start().isAfter(calendar.today())) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Kỳ " + period + " chưa bắt đầu nên chưa lập hóa đơn được.");
		}
		return period;
	}

	private Invoice find(AccessContext access, UUID id) {
		requireScope(access);
		return mapper.findById(id).orElseThrow(InvoiceService::notFound);
	}

	private static void requireScope(AccessContext access) {
		if (!OrganizationScope.covers(access)) {
			throw notFound();
		}
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy hóa đơn.");
	}

}
