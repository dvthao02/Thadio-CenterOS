package com.classos.platform.announcement;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.platform.announcement.AnnouncementResponses.AdminItem;
import com.classos.platform.announcement.AnnouncementResponses.Notice;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/**
 * Thông báo của ClassOS gửi đến trung tâm, hiện trong Management Portal (không gửi email/SMS). Không sửa nội dung đã đăng: gỡ rồi đăng lại,
 * để người đã đọc và người đọc sau không thấy hai bản khác nhau dưới cùng một thông báo.
 */
@Service
@Profile("!migrate-platform")
public class AnnouncementService {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final int MAX_PAGE_SIZE = 100;
	private static final int MAX_DAYS = 366;

	private final AnnouncementMapper mapper;
	private final TenantMapper tenants;
	private final AuditService audit;
	private final Clock clock;

	AnnouncementService(AnnouncementMapper mapper, TenantMapper tenants, AuditService audit, Clock clock) {
		this.mapper = mapper;
		this.tenants = tenants;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public PageResponse<AdminItem> list(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		LocalDate today = today();
		return new PageResponse<>(mapper.list(size, (long) page * size).stream().map(item -> adminItem(item, today)).toList(), page, size, mapper.count());
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public AdminItem publish(AnnouncementRequests.Publish request) {
		LocalDate today = today();
		LocalDate startsOn = request.startsOn() == null ? today : request.startsOn();
		if (request.endsOn().isBefore(today) || request.endsOn().isBefore(startsOn) || request.endsOn().isAfter(today.plusDays(MAX_DAYS))) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Ngày hết hiện phải từ hôm nay, không trước ngày bắt đầu và không quá một năm.");
		}
		if (request.tenantId() != null && tenants.findById(request.tenantId())
				.orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."))
				.getStatus() == TenantStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tổ chức đã lưu trữ, không ai nhận được thông báo.");
		}
		Announcement item = new Announcement();
		item.tenantId = request.tenantId();
		item.audience = request.audience();
		item.level = request.level();
		item.title = request.title().strip();
		item.body = request.body().strip();
		item.startsOn = startsOn;
		item.endsOn = request.endsOn();
		UUID id = mapper.insert(item, currentActor());
		// Nhật ký không chép tiêu đề và nội dung (chữ tự do).
		audit.record(AuditAction.ANNOUNCEMENT_PUBLISHED, id, item.tenantId, null,
				"audience=" + item.audience + ":level=" + item.level + ":from=" + item.startsOn + ":to=" + item.endsOn, null);
		return adminItem(require(id), today);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public AdminItem stop(UUID id) {
		Announcement item = require(id);
		if (mapper.stop(id, currentActor()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Thông báo này đã được gỡ.");
		}
		audit.record(AuditAction.ANNOUNCEMENT_STOPPED, id, item.tenantId, null, "STOPPED", null);
		return adminItem(require(id), today());
	}

	/** Người gọi đã được kiểm quyền thành viên của đúng trung tâm này ở tầng security. */
	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public List<Notice> visible(UUID tenantId, boolean isManager) {
		return mapper.visible(tenantId, today(), isManager).stream()
				.map(item -> new Notice(item.id, item.level, item.title, item.body, item.endsOn))
				.toList();
	}

	private Announcement require(UUID id) {
		return mapper.findById(id).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy thông báo."));
	}

	private static AdminItem adminItem(Announcement item, LocalDate today) {
		String state = item.stoppedAt != null ? "STOPPED" : item.endsOn.isBefore(today) ? "ENDED" : item.startsOn.isAfter(today) ? "SCHEDULED" : "ACTIVE";
		return new AdminItem(item.id, item.tenantId, item.tenantName, item.audience, item.level, item.title, item.body, item.startsOn, item.endsOn, state,
				item.createdByName, item.createdAt);
	}

	private LocalDate today() {
		return LocalDate.now(clock.withZone(ZONE));
	}

	private static UUID currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user.userId() : null;
	}

}
