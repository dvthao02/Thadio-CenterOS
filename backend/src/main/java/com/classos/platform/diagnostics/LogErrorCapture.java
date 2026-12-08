package com.classos.platform.diagnostics;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.function.Consumer;

import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import com.classos.common.web.TraceIdFilter;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.AppenderBase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * Một điểm thu lỗi duy nhất cho cả API và worker: mọi dòng log mức ERROR (kể cả của thư viện) được chuyển vào bảng theo dõi lỗi,
 * nên mã nghiệp vụ chỉ cần ghi log như bình thường. Logback không có mức FATAL: {@code java.lang.Error} được lưu với mức FATAL.
 */
@Component
@Profile("!migrate-platform")
class LogErrorCapture {

	private static final String APPENDER_NAME = "classos-error-tracking";
	// Test giữ nhiều ngữ cảnh Spring trong một JVM: chỉ ngữ cảnh mở sau cùng còn sống mới nhận, để mỗi lỗi ghi một lần.
	private static final Deque<Consumer<ILoggingEvent>> SINKS = new ConcurrentLinkedDeque<>();

	private final Consumer<ILoggingEvent> sink;

	LogErrorCapture(ErrorRecorder recorder, AppVersion version, Clock clock, Environment environment) {
		ErrorSource source = environment.acceptsProfiles(Profiles.of("provision-worker")) ? ErrorSource.WORKER : ErrorSource.API;
		this.sink = event -> recorder.submit(capture(event, source, version.value(), clock));
	}

	@PostConstruct
	void attach() {
		SINKS.addLast(sink);
		if (LoggerFactory.getILoggerFactory() instanceof LoggerContext context) {
			Logger root = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
			synchronized (LogErrorCapture.class) {
				if (root.getAppender(APPENDER_NAME) == null) {
					Appender appender = new Appender();
					appender.setName(APPENDER_NAME);
					appender.setContext(context);
					appender.start();
					root.addAppender(appender);
				}
			}
		}
	}

	@PreDestroy
	void detach() {
		SINKS.remove(sink);
	}

	private static CapturedError capture(ILoggingEvent event, ErrorSource source, String version, Clock clock) {
		IThrowableProxy proxy = event.getThrowableProxy();
		Throwable thrown = proxy instanceof ThrowableProxy actual ? actual.getThrowable() : null;
		StackTraceElement[] caller = event.getCallerData();
		Map<String, String> mdc = event.getMDCPropertyMap();
		OffsetDateTime at = OffsetDateTime.ofInstant(event.getInstant() == null ? Instant.now(clock) : event.getInstant(), ZoneOffset.UTC);
		var context = new CapturedError.Context(source, version, at, mdc.get(TraceIdFilter.MDC_KEY), mdc.get(TraceIdFilter.MDC_METHOD),
				mdc.get(TraceIdFilter.MDC_PATH), uuid(mdc.get(TraceIdFilter.MDC_USER)), uuid(mdc.get(TraceIdFilter.MDC_TENANT)));
		return CapturedError.fromLog(thrown, event.getLoggerName(), String.valueOf(event.getMessage()), event.getFormattedMessage(),
				caller == null || caller.length == 0 ? null : caller[0], context);
	}

	private static UUID uuid(String value) {
		try {
			return value == null ? null : UUID.fromString(value);
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static final class Appender extends AppenderBase<ILoggingEvent> {

		@Override
		protected void append(ILoggingEvent event) {
			Consumer<ILoggingEvent> current = SINKS.peekLast();
			// Luồng ghi lỗi tự bỏ qua log của chính nó để không tạo vòng lặp.
			if (current != null && event.getLevel().isGreaterOrEqual(Level.ERROR)
					&& !"classos-error-recorder".equals(event.getThreadName())) {
				current.accept(event);
			}
		}

	}

}
