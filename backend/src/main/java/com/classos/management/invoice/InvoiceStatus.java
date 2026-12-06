package com.classos.management.invoice;

/** Vòng đời hóa đơn (AGENTS.md §5.5): DRAFT → ISSUED → VOID. TASK-020 chỉ tạo/tính lại/hủy NHÁP; phát hành và điều chỉnh ở TASK-021. */
public enum InvoiceStatus {
	DRAFT, ISSUED, VOID
}
