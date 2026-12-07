package com.classos.identity.account;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.qr.QrSvg;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Đăng ký, xác nhận và tắt xác thực hai lớp (TOTP) của chính tài khoản đang đăng nhập. */
@RestController
@RequestMapping("/api/v1/auth/mfa")
@Profile("!migrate-platform")
class MfaController {

	record MfaStatusResponse(boolean enabled, int recoveryCodesLeft) {
	}

	/** {@code qrSvg} là ảnh SVG của {@code otpauthUri} để hiển thị mã QR mà không cần thư viện phía client. */
	record MfaEnrollmentResponse(String secret, String otpauthUri, String qrSvg) {
	}

	record ConfirmMfaRequest(@NotBlank @Size(max = 32) String code) {
	}

	record RecoveryCodesResponse(List<String> recoveryCodes) {
	}

	record DisableMfaRequest(@NotBlank @Size(max = 1024) String password, @NotBlank @Size(max = 32) String code) {

		@Override
		public String toString() {
			return "DisableMfaRequest[password=***, code=***]";
		}

	}

	private final MfaService mfaService;
	private final AuthService authService;

	MfaController(MfaService mfaService, AuthService authService) {
		this.mfaService = mfaService;
		this.authService = authService;
	}

	@GetMapping
	MfaStatusResponse status(@AuthenticationPrincipal AuthenticatedUser principal) {
		boolean enabled = mfaService.isEnabled(principal.userId());
		return new MfaStatusResponse(enabled, enabled ? mfaService.recoveryCodesLeft(principal.userId()) : 0);
	}

	/** Bí mật chỉ trả ở đây, một lần cho mỗi lần đăng ký; ứng dụng xác thực quét mã QR hoặc nhập tay. */
	@PostMapping("/enroll")
	ResponseEntity<MfaEnrollmentResponse> enroll(@AuthenticationPrincipal AuthenticatedUser principal) {
		MfaService.Enrollment enrollment = mfaService.enroll(principal.userId(), mfaService.accountLabel(principal.userId()));
		String svg = new String(QrSvg.render(enrollment.otpauthUri()), StandardCharsets.UTF_8);
		return ResponseEntity.ok().header("Cache-Control", "no-store")
				.body(new MfaEnrollmentResponse(enrollment.secret(), enrollment.otpauthUri(), svg));
	}

	@PostMapping("/confirm")
	ResponseEntity<RecoveryCodesResponse> confirm(@AuthenticationPrincipal AuthenticatedUser principal, @Valid @RequestBody ConfirmMfaRequest request) {
		return ResponseEntity.ok().header("Cache-Control", "no-store")
				.body(new RecoveryCodesResponse(mfaService.confirm(principal.userId(), request.code())));
	}

	@PostMapping("/disable")
	ResponseEntity<Void> disable(@AuthenticationPrincipal AuthenticatedUser principal, @Valid @RequestBody DisableMfaRequest request) {
		authService.disableMfa(principal, request.password(), request.code());
		return ResponseEntity.noContent().build();
	}

}
