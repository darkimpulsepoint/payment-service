package by.darkimpulsepoint.paymentservice.service;

import by.darkimpulsepoint.paymentservice.client.RandomNumberClient;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import by.darkimpulsepoint.paymentservice.event.PaymentEvent;
import by.darkimpulsepoint.paymentservice.event.PaymentEventProducer;
import by.darkimpulsepoint.paymentservice.exception.RandomNumberUnavailableException;
import by.darkimpulsepoint.paymentservice.mapper.PaymentMapperImpl;
import by.darkimpulsepoint.paymentservice.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentProcessorTest {

    private static final String ID = "p-1";

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private RandomNumberClient randomNumberClient;
    @Mock
    private PaymentEventProducer eventProducer;

    private PaymentProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new PaymentProcessor(paymentRepository, randomNumberClient, eventProducer,
                new PaymentMapperImpl());
    }

    @ParameterizedTest
    @CsvSource({"42, SUCCESS", "0, SUCCESS", "7, FAILED", "-3, FAILED"})
    void process_setsStatusByParityAndSendsEvent(int number, PaymentStatus expected) {
        when(paymentRepository.findById(ID)).thenReturn(Optional.of(payment(PaymentStatus.PENDING)));
        when(randomNumberClient.getRandomNumber()).thenReturn(number);
        when(paymentRepository.completePending(ID, expected)).thenReturn(Optional.of(payment(expected)));

        processor.processAsync(ID);

        ArgumentCaptor<PaymentEvent> captor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(eventProducer).send(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(expected);
        assertThat(captor.getValue().eventType()).isEqualTo("CREATE_PAYMENT");
        verify(paymentRepository).markEventSent(ID);
    }

    @Test
    void process_whenRandomNumberApiFails_leavesPaymentPending() {
        when(paymentRepository.findById(ID)).thenReturn(Optional.of(payment(PaymentStatus.PENDING)));
        when(randomNumberClient.getRandomNumber()).thenThrow(new RandomNumberUnavailableException("down", null));

        processor.process(ID);

        verify(paymentRepository, never()).completePending(any(), any());
        verifyNoInteractions(eventProducer);
    }

    @Test
    void process_whenEventIsNotSent_doesNotMarkIt() {
        when(paymentRepository.findById(ID)).thenReturn(Optional.of(payment(PaymentStatus.SUCCESS)));
        doThrow(new IllegalStateException("kafka is down")).when(eventProducer).send(any());

        processor.process(ID);

        verify(paymentRepository, never()).markEventSent(any());
    }

    @Test
    void process_completedPaymentWithoutEvent_onlySendsEvent() {
        when(paymentRepository.findById(ID)).thenReturn(Optional.of(payment(PaymentStatus.FAILED)));

        processor.process(ID);

        verifyNoInteractions(randomNumberClient);
        verify(eventProducer).send(any());
        verify(paymentRepository).markEventSent(ID);
    }

    @Test
    void process_whenCompletedConcurrently_sendsNothing() {
        when(paymentRepository.findById(ID)).thenReturn(Optional.of(payment(PaymentStatus.PENDING)));
        when(randomNumberClient.getRandomNumber()).thenReturn(2);
        when(paymentRepository.completePending(ID, PaymentStatus.SUCCESS)).thenReturn(Optional.empty());

        processor.process(ID);

        verifyNoInteractions(eventProducer);
    }

    @Test
    void process_finishedPayment_doesNothing() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        payment.setEventSent(true);
        when(paymentRepository.findById(ID)).thenReturn(Optional.of(payment));

        processor.process(ID);

        verifyNoInteractions(randomNumberClient, eventProducer);
    }

    private static Payment payment(PaymentStatus status) {
        Payment payment = new Payment();
        payment.setId(ID);
        payment.setOrderId(105L);
        payment.setStatus(status);
        return payment;
    }
}
