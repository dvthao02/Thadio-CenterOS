package com.classos.management.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
	public PageResponse<InvoiceSummaryResponse> list(AccessContext access, UUID studentId, String period, InvoiceStatus status, PaymentStatus paymentStatus, int page,
			int size) {
		Paging.validate(page, size);
		LocalDate periodStart = period == null || period.isBlank() ? null : BillingPeriod.parse(period).start();
		if (!OrganizationScope.covers(access)) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		List<InvoiceSummaryResponse> items = mapper.list(studentId, periodStart, status, paymentStatus, size, Paging.offset(page, size)).stream().map(InvoiceAssembler::summary).toList();
		return new PageResponse<>(items, page, size, mapper.count(studentId, periodStart, status, paymentStatus));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public InvoiceResponse get(AccessContext access, UUID id) {
		Invoice invoice = find(access, id);
		return detail(invoice, List.of());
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
		return detail(find(access, id), List.of());
	}

	/** Phát hành nháp (AGENTS.md §5.4 bước 4): đánh số, chốt snapshot, từ đây dòng và tổng bất biến (trigger DB). */
	@Transactional(transactionManager = "tenantTransactionManager")
	public InvoiceResponse issue(AccessContext access, UUID id, IssueInvoiceRequest request) {
		Invoice invoice = find(access, id);
		mapper.lockStudent(invoice.getStudentId());
		issueLocked(access, find(access, id), request.version(), Boolean.TRUE.equals(request.acceptWarnings())).ifPresent(refusal -> {
			throw refusal.error();
		});
		return detail(find(access, id), List.of());
	}

	/** Phát hành nhiều nháp trong một transaction; nháp không đủ điều kiện được bỏ qua kèm lý do, các nháp còn lại vẫn phát hành. */
	@Transactional(transactionManager = "tenantTransactionManager")
	public IssueBatchResponse issueBatch(AccessContext access, IssueBatchRequest request) {
		requireScope(access);
		mapper.lockStudentsOfInvoices(request.invoices().stream().map(IssueBatchRequest.Draft::id).toList());
		int issued = 0;
		List<IssueBatchResponse.Skipped> skipped = new ArrayList<>();
		for (IssueBatchRequest.Draft draft : request.invoices()) {
			Invoice invoice = find(access, draft.id());
			Optional<Refusal> refusal = issueLocked(access, invoice, draft.version(), Boolean.TRUE.equals(request.acceptWarnings()));
			if (refusal.isEmpty()) {
				issued++;
				continue;
			}
			skipped.add(new IssueBatchResponse.Skipped(invoice.getId(), invoice.getStudentName(), refusal.get().error().getMessage(), refusal.get().needsConfirmation()));
		}
		return new IssueBatchResponse(issued, skipped);
	}

	private record Refusal(ApiException error, boolean needsConfirmation) {
	}

	private static Optional<Refusal> refuse(ErrorCode code, String message) {
		return Optional.of(new Refusal(new ApiException(code, message), false));
	}

	/** Gọi khi đã khóa học viên. Mọi điều kiện được kiểm trước khi ghi nên bị từ chối thì chưa có gì thay đổi. */
	private Optional<Refusal> issueLocked(AccessContext access, Invoice invoice, long version, boolean acceptWarnings) {
		UUID id = invoice.getId();
		if (invoice.getStatus() != InvoiceStatus.DRAFT) {
			return refuse(ErrorCode.RESOURCE_CONFLICT, "Chỉ phát hành được hóa đơn nháp; hóa đơn này đang ở trạng thái " + invoice.getStatus() + ".");
		}
		if (invoice.getVersion() != version) {
			return refuse(ErrorCode.RESOURCE_CONFLICT, "Hóa đơn nháp đã được thay đổi. Hãy tải lại rồi xem lại trước khi phát hành.");
		}
		BillingPeriod period = BillingPeriod.of(invoice.getPeriodStart());
		if (!period.end().isBefore(calendar.today())) {
			return refuse(ErrorCode.RESOURCE_CONFLICT, "Kỳ " + period + " chưa kết thúc; chỉ phát hành hóa đơn sau khi kỳ đã kết thúc để không bỏ sót buổi học.");
		}
		InvoiceCalculator.Result result = calculate(invoice.getStudentId(), period);
		List<InvoiceItem> stored = mapper.listItems(id);
		if (stored.isEmpty() || result.total().signum() <= 0) {
			return refuse(ErrorCode.NOTHING_TO_BILL, "Hóa đơn không có khoản phí nào để phát hành.");
		}
		if (!sameLines(stored, result)) {
			return refuse(ErrorCode.RESOURCE_CONFLICT,
					"Điểm danh hoặc chính sách học phí đã thay đổi sau lần tính nháp gần nhất. Hãy tính lại nháp, xem lại rồi phát hành.");
		}
		if (!result.warnings().isEmpty() && !acceptWarnings) {
			return Optional.of(new Refusal(new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Còn cảnh báo khi tính (" + result.warnings().stream().map(InvoiceCalculator.Warning::code).distinct().toList()
							+ "). Hãy xử lý hoặc gửi acceptWarnings=true để vẫn phát hành."),
					true));
		}
		int year = Year.from(calendar.today()).getValue();
		String number = String.format("HD-%d-%06d", year, mapper.nextInvoiceNumber(year));
		if (mapper.issue(id, number, access.userId(), version) == 0) {
			// Ném chứ không trả về: số vừa cấp phải được rollback để dãy số không hở.
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hóa đơn nháp đã được thay đổi. Hãy tải lại rồi thử lại.");
		}
		audit.record(access.userId(), "invoice.issued", "invoice", id, null, number + ":" + FeeAmount.format(invoice.getTotal()), null);
		return Optional.empty();
	}

	/** Hóa đơn của một kỳ cho màn thu theo đợt. */
	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public CollectionResponse collection(AccessContext access, String periodText, UUID classId) {
		BillingPeriod period = BillingPeriod.parse(periodText);
		boolean periodEnded = period.end().isBefore(calendar.today());
		if (!OrganizationScope.covers(access)) {
			return new CollectionResponse(period.toString(), periodEnded, List.of());
		}
		List<Invoice> invoices = mapper.collection(period.start(), classId, MAX_BATCH_STUDENTS + 1);
		if (invoices.size() > MAX_BATCH_STUDENTS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Kỳ này có hơn " + MAX_BATCH_STUDENTS + " hóa đơn. Hãy lọc theo lớp.");
		}
		return new CollectionResponse(period.toString(), periodEnded, invoices.stream().map(InvoiceAssembler::collectionItem).toList());
	}

	/** Ghi lại là đã báo phí cho phụ huynh (người dùng tự gửi; ClassOS không gửi tin). */
	@Transactional(transactionManager = "tenantTransactionManager")
	public InvoiceNoticeResponse recordNotice(AccessContext access, UUID id) {
		Invoice invoice = find(access, id);
		if (invoice.getStatus() != InvoiceStatus.ISSUED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chỉ báo phí cho hóa đơn đã phát hành.");
		}
		return new InvoiceNoticeResponse(mapper.insertNotice(id, access.userId()));
	}

	/** Điều chỉnh số phải thu của hóa đơn đã phát hành bằng một dòng điều chỉnh có dấu, có lý do (BR-008); không sửa dòng hay tổng gốc. */
	@Transactional(transactionManager = "tenantTransactionManager")
	public InvoiceResponse adjust(AccessContext access, UUID id, AdjustInvoiceRequest request) {
		BigDecimal amount = FeeAmount.parseSigned(request.amount());
		String reason = Texts.blankToNull(request.reason());
		if (reason == null) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Điều chỉnh bắt buộc có lý do.");
		}
		Invoice invoice = find(access, id);
		mapper.lockStudent(invoice.getStudentId());
		invoice = find(access, id);
		if (invoice.getStatus() != InvoiceStatus.ISSUED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chỉ điều chỉnh được hóa đơn đã phát hành; hóa đơn này đang ở trạng thái " + invoice.getStatus() + ".");
		}
		BigDecimal before = invoice.getPayableTotal();
		if (before.add(amount).compareTo(invoice.getPaidTotal()) < 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Điều chỉnh làm số phải thu thấp hơn số đã thu (phải thu " + FeeAmount.format(before) + ", đã thu "
					+ FeeAmount.format(invoice.getPaidTotal()) + ").");
		}
		mapper.insertAdjustment(id, amount, reason, access.userId());
		mapper.touch(id);
		audit.record(access.userId(), "invoice.adjusted", "invoice", id, FeeAmount.format(before), FeeAmount.format(before.add(amount)), reason);
		return detail(find(access, id), List.of());
	}

	/** Hủy hóa đơn đã phát hành (có lý do + audit). Sau khi hủy, kỳ đó được lập hóa đơn mới. */
	@Transactional(transactionManager = "tenantTransactionManager")
	public InvoiceResponse voidIssued(AccessContext access, UUID id, VoidInvoiceRequest request) {
		String reason = Texts.blankToNull(request.reason());
		if (reason == null) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Hủy hóa đơn bắt buộc có lý do.");
		}
		Invoice invoice = find(access, id);
		mapper.lockStudent(invoice.getStudentId());
		invoice = find(access, id);
		if (invoice.getStatus() == InvoiceStatus.ISSUED && invoice.getPaidTotal().signum() > 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hóa đơn đã có thanh toán (" + FeeAmount.format(invoice.getPaidTotal()) + "); hãy hủy các phiếu thu liên quan trước khi hủy hóa đơn.");
		}
		if (mapper.voidIssued(id, reason) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chỉ hủy được hóa đơn đã phát hành bằng thao tác này (nháp dùng discard); hiện là " + find(access, id).getStatus() + ".");
		}
		audit.record(access.userId(), "invoice.voided", "invoice", id, FeeAmount.format(invoice.getPayableTotal()), "VOID", reason);
		return detail(find(access, id), List.of());
	}

	/** Xem trước kết quả tính lại theo dữ kiện hiện tại, không ghi gì (dùng để quyết định điều chỉnh sau phát hành). */
	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public InvoiceRecalculationResponse recalculation(AccessContext access, UUID id) {
		Invoice invoice = find(access, id);
		if (invoice.getStatus() == InvoiceStatus.VOID) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hóa đơn đã hủy không có gì để tính lại.");
		}
		InvoiceCalculator.Result result = calculate(invoice.getStudentId(), BillingPeriod.of(invoice.getPeriodStart()));
		BigDecimal current = invoice.getPayableTotal();
		return new InvoiceRecalculationResponse(FeeAmount.format(result.total()), FeeAmount.format(current), result.total().subtract(current).toPlainString(),
				result.lines().stream().map(InvoiceAssembler::item).toList(), result.warnings().stream().map(InvoiceAssembler::warning).toList());
	}

	private InvoiceResponse detail(Invoice invoice, List<InvoiceWarningResponse> warnings) {
		return InvoiceAssembler.detail(invoice, mapper.listItems(invoice.getId()), mapper.listAdjustments(invoice.getId()), warnings);
	}

	private static boolean sameLines(List<InvoiceItem> stored, InvoiceCalculator.Result result) {
		if (stored.size() != result.lines().size()) {
			return false;
		}
		for (int i = 0; i < stored.size(); i++) {
			InvoiceItem item = stored.get(i);
			InvoiceCalculator.Line line = result.lines().get(i);
			if (!item.getEnrollmentId().equals(line.enrollmentId()) || item.getItemType() != line.type() || !item.getFeePolicyId().equals(line.feePolicyId())
					|| item.getQuantity() != line.quantity() || item.getUnitAmount().compareTo(line.unitAmount()) != 0) {
				return false;
			}
		}
		return true;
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
			response = detail(saved, result.warnings().stream().map(InvoiceAssembler::warning).toList());
		}
		return new Draft(outcome, response);
	}

	private InvoiceCalculator.Result calculate(UUID studentId, BillingPeriod period) {
		String zone = BusinessCalendar.DEFAULT_ZONE.getId();
		OffsetDateTime from = period.start().atStartOfDay(BusinessCalendar.DEFAULT_ZONE).toOffsetDateTime();
		OffsetDateTime to = period.end().plusDays(1).atStartOfDay(BusinessCalendar.DEFAULT_ZONE).toOffsetDateTime();
		List<EnrollmentFact> enrollments = mapper.enrollmentFacts(studentId, period.start(), period.end());
		List<PolicyFact> policies = mapper.policyFacts(studentId, period.start(), period.end(), zone);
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
