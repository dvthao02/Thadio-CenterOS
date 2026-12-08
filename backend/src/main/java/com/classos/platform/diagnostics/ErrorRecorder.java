package com.classos.platform.diagnostics;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import jakarta.annotation.PreDestroy;

/**
 * Ghi lỗi vào DB trên một luồng riêng: việc theo dõi lỗi không được làm chậm, làm hỏng request đang lỗi hay ăn hết kết nối.
 * Hàng đợi có giới hạn; đầy thì bỏ (log gốc vẫn còn trên console). Ghi thất bại chỉ cảnh báo, không bao giờ ghi mức ERROR (tránh vòng lặp).
 */
@Component
@Profile("!migrate-platform")
class ErrorRecorder {

	private static final Logger log = LoggerFactory.getLogger(ErrorRecorder.class);
	private static final int QUEUE_SIZE = 200;
	private static final int KEPT_OCCURRENCES = 50;
	// Trình duyệt gửi lên: chặn một tài khoản làm phình bảng bằng vô số thông điệp khác nhau.
	private static final int MAX_OPEN_BROWSER_GROUPS = 500;

	private final ErrorMapper mapper;
	private final TransactionTemplate transaction;
	private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<>(QUEUE_SIZE), runnable -> {
				Thread thread = new Thread(runnable, "classos-error-recorder");
				thread.setDaemon(true);
				return thread;
			}, new ThreadPoolExecutor.DiscardPolicy());

	ErrorRecorder(ErrorMapper mapper, @Qualifier("platformTransactionManager") PlatformTransactionManager transactionManager) {
		this.mapper = mapper;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	void submit(CapturedError error) {
		executor.execute(() -> {
			try {
				save(error);
			}
			catch (RuntimeException ex) {
				log.warn("Không lưu được lỗi vào bảng theo dõi ({})", ex.getClass().getSimpleName());
			}
		});
	}

	private void save(CapturedError error) {
		transaction.executeWithoutResult(status -> {
			if (error.source() == ErrorSource.WEB && mapper.findIdByFingerprint(error.fingerprint()) == null
					&& mapper.countOpenFrom(ErrorSource.WEB.name()) >= MAX_OPEN_BROWSER_GROUPS) {
				return;
			}
			mapper.insertGroup(error);
			mapper.touchGroup(error);
			var eventId = mapper.findIdByFingerprint(error.fingerprint());
			mapper.insertOccurrence(eventId, error);
			mapper.pruneOccurrences(eventId, KEPT_OCCURRENCES);
		});
	}

	@PreDestroy
	void shutdown() throws InterruptedException {
		executor.shutdown();
		executor.awaitTermination(5, TimeUnit.SECONDS);
	}

}
