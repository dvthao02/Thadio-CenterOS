package com.classos.management.settings;

import java.time.temporal.ChronoUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.identity.access.AccessContext;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.RecordStatus;
import com.classos.management.student.StudentMapper;
import com.classos.tenancy.TenantPlan;

@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PlanUsageService {

	private final TenantPlan plan;
	private final StudentMapper students;
	private final BusinessCalendar calendar;

	PlanUsageService(TenantPlan plan, StudentMapper students, BusinessCalendar calendar) {
		this.plan = plan;
		this.students = students;
		this.calendar = calendar;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PlanUsageResponse get(AccessContext access) {
		TenantPlan.Snapshot snapshot = plan.current(access.tenantId());
		Long daysLeft = snapshot.endsOn() == null || "EXPIRED".equals(snapshot.state()) ? null : Math.max(0, ChronoUnit.DAYS.between(calendar.today(), snapshot.endsOn()));
		return new PlanUsageResponse(snapshot.planCode(), snapshot.planName(), snapshot.state(), snapshot.endsOn(), daysLeft, snapshot.studentLimit(),
				students.count(RecordStatus.ACTIVE, null, null));
	}

}
