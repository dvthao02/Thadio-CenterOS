package com.classos.management.payment;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AllocationRequest(@NotNull UUID invoiceId, @NotBlank String amount) {
}
