package com.classos.platform.diagnostics;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;

import jakarta.validation.Valid;

/**
 * Nhận lỗi giao diện từ cả ba cổng. Chỉ cần đăng nhập (không cần permission): ai gặp lỗi cũng phải báo được,
 * và endpoint không trả lại gì.
 */
@RestController
@Profile("!migrate-platform")
public class ClientErrorController {

	private final DiagnosticsService service;

	ClientErrorController(DiagnosticsService service) {
		this.service = service;
	}

	@PostMapping("/api/v1/client-errors")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void report(@Valid @RequestBody DiagnosticsRequests.BrowserError request, @AuthenticationPrincipal AuthenticatedUser principal) {
		service.reportFromBrowser(request, principal.userId());
	}

}
