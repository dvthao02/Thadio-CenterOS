package com.classos.management.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VoidPaymentRequest(@NotBlank @Size(max = 500) String reason) {
}
