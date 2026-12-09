package com.classos.management.invoice;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Phát hành nhiều nháp client đã xem; mỗi nháp kèm {@code version} như phát hành từng cái. */
public record IssueBatchRequest(@NotEmpty @Size(max = InvoiceService.MAX_BATCH_STUDENTS) List<@NotNull @Valid Draft> invoices, Boolean acceptWarnings) {

	public record Draft(@NotNull UUID id, @NotNull Long version) {
	}

}
