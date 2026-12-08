package com.classos.platform.diagnostics;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Một loại lỗi (đã gom nhóm). Ngữ cảnh request là của lần gần nhất. */
public class ErrorEvent {

	private UUID id;
	private String source;
	private String severity;
	private String errorType;
	private String message;
	private String location;
	private String stackTrace;
	private String appVersion;
	private long occurrences;
	private OffsetDateTime firstSeenAt;
	private OffsetDateTime lastSeenAt;
	private String status;
	private OffsetDateTime statusChangedAt;
	private String statusChangedByName;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public String getSource() {
		return source;
	}

	public void setSource(String source) {
		this.source = source;
	}

	public String getSeverity() {
		return severity;
	}

	public void setSeverity(String severity) {
		this.severity = severity;
	}

	public String getErrorType() {
		return errorType;
	}

	public void setErrorType(String errorType) {
		this.errorType = errorType;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	public String getLocation() {
		return location;
	}

	public void setLocation(String location) {
		this.location = location;
	}

	public String getStackTrace() {
		return stackTrace;
	}

	public void setStackTrace(String stackTrace) {
		this.stackTrace = stackTrace;
	}

	public String getAppVersion() {
		return appVersion;
	}

	public void setAppVersion(String appVersion) {
		this.appVersion = appVersion;
	}

	public long getOccurrences() {
		return occurrences;
	}

	public void setOccurrences(long occurrences) {
		this.occurrences = occurrences;
	}

	public OffsetDateTime getFirstSeenAt() {
		return firstSeenAt;
	}

	public void setFirstSeenAt(OffsetDateTime firstSeenAt) {
		this.firstSeenAt = firstSeenAt;
	}

	public OffsetDateTime getLastSeenAt() {
		return lastSeenAt;
	}

	public void setLastSeenAt(OffsetDateTime lastSeenAt) {
		this.lastSeenAt = lastSeenAt;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public OffsetDateTime getStatusChangedAt() {
		return statusChangedAt;
	}

	public void setStatusChangedAt(OffsetDateTime statusChangedAt) {
		this.statusChangedAt = statusChangedAt;
	}

	public String getStatusChangedByName() {
		return statusChangedByName;
	}

	public void setStatusChangedByName(String statusChangedByName) {
		this.statusChangedByName = statusChangedByName;
	}

}
