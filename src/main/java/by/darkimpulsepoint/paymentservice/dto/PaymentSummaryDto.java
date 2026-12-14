package by.darkimpulsepoint.paymentservice.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentSummaryDto(Long userId, Instant from, Instant to, BigDecimal total) {
}
