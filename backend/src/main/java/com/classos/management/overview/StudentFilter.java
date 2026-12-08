package com.classos.management.overview;

import java.util.UUID;

/**
 * Điều kiện lọc học viên. {@code withGuardian} và {@code withDebt} theo quyền của người gọi: khi tắt, truy vấn không đọc tới bảng
 * người giám hộ hay hóa đơn.
 */
record StudentFilter(String status, String pattern, UUID classId, boolean onlyDebtors, UUID assignedUserId, boolean withGuardian,
		boolean withDebt) {
}
