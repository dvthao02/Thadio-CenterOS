package com.classos.management.invoice;

import jakarta.validation.constraints.Size;

public record DiscardInvoiceRequest(@Size(max = 500) String reason) {
}
