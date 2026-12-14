package by.darkimpulsepoint.paymentservice.service;

import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentRecoveryJobTest {

    private final PaymentRepository paymentRepository = mock(PaymentRepository.class);
    private final PaymentProcessor paymentProcessor = mock(PaymentProcessor.class);

    @Test
    void recover_processesOnlyOldUnfinishedPayments() {
        when(paymentRepository.findTop100ByEventSentFalseAndTimestampBeforeOrderByTimestamp(any()))
                .thenReturn(List.of(payment("p-1"), payment("p-2")));

        new PaymentRecoveryJob(paymentRepository, paymentProcessor, Duration.ofMinutes(1)).recover();

        verify(paymentProcessor).process("p-1");
        verify(paymentProcessor).process("p-2");
        ArgumentCaptor<Instant> before = ArgumentCaptor.forClass(Instant.class);
        verify(paymentRepository)
                .findTop100ByEventSentFalseAndTimestampBeforeOrderByTimestamp(before.capture());
        assertThat(before.getValue())
                .isCloseTo(Instant.now().minus(Duration.ofMinutes(1)), within(10, ChronoUnit.SECONDS));
    }

    private static Payment payment(String id) {
        Payment payment = new Payment();
        payment.setId(id);
        return payment;
    }
}
