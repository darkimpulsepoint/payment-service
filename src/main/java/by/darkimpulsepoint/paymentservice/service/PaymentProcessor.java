package by.darkimpulsepoint.paymentservice.service;

import by.darkimpulsepoint.paymentservice.client.RandomNumberClient;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import by.darkimpulsepoint.paymentservice.event.PaymentEventProducer;
import by.darkimpulsepoint.paymentservice.mapper.PaymentMapper;
import by.darkimpulsepoint.paymentservice.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Completes a payment: gets the result, saves it and sends CREATE_PAYMENT. Every step can be repeated,
 * so after a failure {@link PaymentRecoveryJob} simply starts the processing again.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentProcessor {

    private final PaymentRepository paymentRepository;
    private final RandomNumberClient randomNumberClient;
    private final PaymentEventProducer eventProducer;
    private final PaymentMapper paymentMapper;

    @Async
    public void processAsync(String paymentId) {
        process(paymentId);
    }

    public void process(String paymentId) {
        try {
            paymentRepository.findById(paymentId)
                    .map(this::complete)
                    .filter(payment -> !payment.isEventSent())
                    .ifPresent(this::sendEvent);
        } catch (RuntimeException ex) {
            log.error("Payment {} is not completed yet, it will be processed again", paymentId, ex);
        }
    }

    /** Returns null if the payment has been completed concurrently: the other side sends the event. */
    private Payment complete(Payment payment) {
        if (payment.getStatus() != PaymentStatus.PENDING) {
            return payment;
        }
        boolean even = randomNumberClient.getRandomNumber() % 2 == 0;
        return paymentRepository.completePending(payment.getId(), even ? PaymentStatus.SUCCESS : PaymentStatus.FAILED)
                .orElse(null);
    }

    private void sendEvent(Payment payment) {
        eventProducer.send(paymentMapper.toEvent(payment));
        paymentRepository.markEventSent(payment.getId());
        log.info("Payment {} of order {} is {}", payment.getId(), payment.getOrderId(), payment.getStatus());
    }
}
