package by.darkimpulsepoint.paymentservice.event;

import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentEvent(
        String eventType,
        String paymentId,
        Long orderId,
        Long userId,
        PaymentStatus status,
        BigDecimal paymentAmount,
        Instant timestamp) {

    public static final String CREATE_PAYMENT = "CREATE_PAYMENT";
}
