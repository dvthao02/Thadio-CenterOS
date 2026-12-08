package com.classos.common.web;

import java.util.Arrays;

import org.springframework.stereotype.Component;

/**
 * Số liệu request của tiến trình API kể từ lúc khởi động, nằm trong bộ nhớ: đủ cho một máy chủ ở giai đoạn pilot.
 * Phần trăm thời gian phản hồi tính trên {@value #WINDOW} request gần nhất.
 */
@Component
public class RequestMetrics {

	private static final int WINDOW = 1000;

	/** Request chậm hơn mức này được đếm riêng và ghi log mức WARN. */
	public static final long SLOW_MILLIS = 1000;

	/** {@code p95Millis} là null khi chưa có request nào. */
	public record Snapshot(long total, long clientErrors, long serverErrors, long slow, Long p95Millis) {
	}

	private final long[] durations = new long[WINDOW];
	private long total;
	private long clientErrors;
	private long serverErrors;
	private long slow;

	public synchronized void record(int status, long millis) {
		durations[(int) (total % WINDOW)] = millis;
		total++;
		if (status >= 500) {
			serverErrors++;
		}
		else if (status >= 400) {
			clientErrors++;
		}
		if (millis >= SLOW_MILLIS) {
			slow++;
		}
	}

	public synchronized Snapshot snapshot() {
		int size = (int) Math.min(total, WINDOW);
		Long p95 = null;
		if (size > 0) {
			long[] sorted = Arrays.copyOf(durations, size);
			Arrays.sort(sorted);
			p95 = sorted[Math.max(0, (int) Math.ceil(size * 0.95) - 1)];
		}
		return new Snapshot(total, clientErrors, serverErrors, slow, p95);
	}

}
