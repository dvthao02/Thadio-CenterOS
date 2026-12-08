package com.classos.management.enrollment;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.TenantAuditService;

/**
 * Đóng ghi danh khi học viên nghỉ hoặc lớp kết thúc (BRD NH1, quyết định PO 2026-12-08): cùng transaction với việc đổi trạng thái, nên hoặc
 * đổi cả hai hoặc không đổi gì. Phí các buổi đã học đến ngày cuối vẫn tính bình thường.
 * <p>Ngày cuối không được sớm hơn ngày bắt đầu của một ghi danh còn mở hoặc buổi đã điểm danh, để không bỏ mất khoản phải thu.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class EnrollmentClosing {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private final EnrollmentMapper mapper;
	private final BusinessCalendar calendar;
	private final TenantAuditService audit;

	EnrollmentClosing(EnrollmentMapper mapper, BusinessCalendar calendar, TenantAuditService audit) {
		this.mapper = mapper;
		this.calendar = calendar;
		this.audit = audit;
	}

	@Transactional(transactionManager = "tenantTransactionManager", propagation = Propagation.MANDATORY)
	public void closeForStudent(UUID actorUserId, UUID studentId, LocalDate lastDay) {
		close(actorUserId, studentId, null, lastDay, "student", studentId);
	}

	@Transactional(transactionManager = "tenantTransactionManager", propagation = Propagation.MANDATORY)
	public void closeForClass(UUID actorUserId, UUID classId, LocalDate lastDay) {
		close(actorUserId, null, classId, lastDay, "classroom", classId);
	}

	private void close(UUID actorUserId, UUID studentId, UUID classId, LocalDate requested, String entityType, UUID entityId) {
		LocalDate lastDay = requested != null ? requested : calendar.today();
		LocalDate usedUntil = mapper.latestUseAfter(studentId, classId, lastDay).orElse(null);
		if (usedUntil != null) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Ngày kết thúc phải từ " + DAY.format(usedUntil)
					+ " trở đi: đã có ghi danh bắt đầu hoặc buổi đã điểm danh đến ngày đó.");
		}
		int closed = mapper.closeAfter(studentId, classId, lastDay);
		if (closed > 0) {
			audit.record(actorUserId, "enrollment.closed", entityType, entityId, null, closed + " ghi danh, ngày cuối " + lastDay, null);
		}
	}

}
