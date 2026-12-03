package com.classos.platform.identity;

import java.util.UUID;

/** Người dùng đã xác thực của request hiện tại (principal trong SecurityContext). Role/permission thêm ở TASK-008. */
public record AuthenticatedUser(UUID userId, UUID sessionId) {
}
