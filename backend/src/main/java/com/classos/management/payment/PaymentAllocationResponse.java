package com.classos.management.payment;

import java.util.UUID;

public record PaymentAllocationResponse(UUID invoiceId, String invoiceNumber, String period, String amount) {
}
