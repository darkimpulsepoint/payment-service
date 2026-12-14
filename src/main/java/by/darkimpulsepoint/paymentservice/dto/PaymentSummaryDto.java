package by.darkimpulsepoint.paymentservice.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** Sum of successful payments in [from, to). The user id is null for the whole platform. */
public record PaymentSummaryDto(Long userId, Instant from, Instant to, BigDecimal total) {
}
