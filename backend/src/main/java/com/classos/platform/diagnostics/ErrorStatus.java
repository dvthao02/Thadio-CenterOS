package com.classos.platform.diagnostics;

public enum ErrorStatus {
	OPEN,
	/** Đã sửa. Xảy ra lại thì tự mở lại. */
	RESOLVED,
	/** Không quan tâm. Xảy ra lại vẫn đếm nhưng không mở lại. */
	IGNORED
}
