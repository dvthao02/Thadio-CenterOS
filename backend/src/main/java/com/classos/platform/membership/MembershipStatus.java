package com.classos.platform.membership;

/** Chỉ membership {@code ACTIVE} có hiệu lực. Không xóa dòng: thu hồi là đổi trạng thái để giữ lịch sử. */
public enum MembershipStatus {
	ACTIVE,
	SUSPENDED,
	REVOKED
}
