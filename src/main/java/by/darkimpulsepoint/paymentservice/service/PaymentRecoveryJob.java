package by.darkimpulsepoint.paymentservice.service;

import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/** Finishes payments that were interrupted by a restart or by an unavailable random number API or Kafka. */
@Component
public class PaymentRecoveryJob {

    private final PaymentRepository paymentRepository;
    private final PaymentProcessor paymentProcessor;
    private final Duration minAge;

    public PaymentRecoveryJob(PaymentRepository paymentRepository,
                              PaymentProcessor paymentProcessor,
                              @Value("${payment.recovery.min-age}") Duration minAge) {
        this.paymentRepository = paymentRepository;
        this.paymentProcessor = paymentProcessor;
        this.minAge = minAge;
    }

    @Scheduled(fixedDelayString = "${payment.recovery.interval}")
    public void recover() {
        // younger payments are probably being processed right now
        paymentRepository.findTop100ByEventSentFalseAndTimestampBeforeOrderByTimestamp(Instant.now().minus(minAge))
                .stream()
                .map(Payment::getId)
                .forEach(paymentProcessor::process);
    }
}
