package com.classos.identity.membership;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/auth")
@Profile("!migrate-platform")
class MembershipController {

	private final MembershipService membershipService;

	MembershipController(MembershipService membershipService) {
		this.membershipService = membershipService;
	}

	/** Các tổ chức đang hoạt động của tôi (chỉ membership ACTIVE ở tenant ACTIVE), để chọn tổ chức sau khi đăng nhập. */
	@GetMapping("/memberships")
	List<MembershipResponse> myMemberships(@AuthenticationPrincipal AuthenticatedUser principal) {
		return membershipService.listMine(principal.userId()).stream().map(MembershipResponse::from).toList();
	}

	/** Quyền platform của tôi (rỗng với tài khoản thường), để frontend quyết định có hiện Admin Portal hay không. */
	@GetMapping("/platform-access")
	PlatformAccessResponse myPlatformAccess(@AuthenticationPrincipal AuthenticatedUser principal) {
		return new PlatformAccessResponse(membershipService.listMyPlatformPermissions(principal.userId()));
	}

}
