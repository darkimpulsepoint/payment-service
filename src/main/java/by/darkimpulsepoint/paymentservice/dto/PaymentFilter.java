package by.darkimpulsepoint.paymentservice.dto;

import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;

public record PaymentFilter(Long userId, Long orderId, PaymentStatus status) {
}
