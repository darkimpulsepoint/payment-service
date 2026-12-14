package by.darkimpulsepoint.paymentservice.repository;

import by.darkimpulsepoint.paymentservice.dto.PaymentFilter;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface PaymentRepositoryCustom {

    Page<Payment> findAllByFilter(PaymentFilter filter, Pageable pageable);

    BigDecimal sumSuccessful(Long userId, Instant from, Instant to);

    Optional<Payment> completePending(String id, PaymentStatus status);

    void markEventSent(String id);
}
