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

    /** Sum of successful payments in [from, to), of all users if the user id is null. */
    BigDecimal sumSuccessful(Long userId, Instant from, Instant to);

    /**
     * Sets the final status if the payment is still PENDING.
     *
     * @return the updated payment, or empty if another thread or instance has already completed it
     */
    Optional<Payment> completePending(String id, PaymentStatus status);

    void markEventSent(String id);
}
