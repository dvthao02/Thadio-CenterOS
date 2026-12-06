package com.classos.management.fee;

import java.time.LocalDate;
import java.util.UUID;

/** {@code effectiveTo} null nghĩa là đang áp dụng. {@code amount} là chuỗi số nguyên đồng. */
public record FeeAssignmentResponse(UUID id, UUID feePolicyId, String policyName, FeePolicyType policyType, String amount, String currency,
		LocalDate effectiveFrom, LocalDate effectiveTo) {
}
