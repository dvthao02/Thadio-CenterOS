package com.classos.management.invoice;

import java.util.UUID;

/** Tiền là chuỗi số nguyên đồng. */
public record InvoiceItemResponse(UUID id, InvoiceItemType type, UUID enrollmentId, UUID classId, String className, UUID feePolicyId,
		String policyName, String description, int quantity, String unitAmount, String amount) {
}
