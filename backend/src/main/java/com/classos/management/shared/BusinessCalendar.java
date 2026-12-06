package com.classos.management.shared;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** "Hôm nay" theo ngày nghiệp vụ của tổ chức (mặc định Asia/Ho_Chi_Minh, AGENTS.md §6.2); múi giờ theo tổ chức sẽ cấu hình sau. */
@Component
@Profile("!migrate-platform")
public class BusinessCalendar {

	public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private final Clock clock;

	BusinessCalendar(Clock clock) {
		this.clock = clock;
	}

	public LocalDate today() {
		return LocalDate.now(clock.withZone(DEFAULT_ZONE));
	}

}
