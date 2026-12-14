package by.darkimpulsepoint.paymentservice.dto;

import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;

/** Conditions are combined with AND, a null one is not applied. */
public record PaymentFilter(Long userId, Long orderId, PaymentStatus status) {
}
