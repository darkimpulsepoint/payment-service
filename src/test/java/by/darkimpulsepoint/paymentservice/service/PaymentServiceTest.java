package by.darkimpulsepoint.paymentservice.service;

import by.darkimpulsepoint.paymentservice.dto.CreatePaymentRequest;
import by.darkimpulsepoint.paymentservice.dto.PaymentDto;
import by.darkimpulsepoint.paymentservice.dto.PaymentFilter;
import by.darkimpulsepoint.paymentservice.dto.PaymentSummaryDto;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import by.darkimpulsepoint.paymentservice.exception.DuplicateEntityException;
import by.darkimpulsepoint.paymentservice.exception.InvalidRequestException;
import by.darkimpulsepoint.paymentservice.exception.ResourceNotFoundException;
import by.darkimpulsepoint.paymentservice.mapper.PaymentMapperImpl;
import by.darkimpulsepoint.paymentservice.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final String PAYMENT_ID = "p-1";
    private static final Long USER_ID = 7L;
    private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2027-01-01T00:00:00Z");
    private static final CreatePaymentRequest REQUEST = new CreatePaymentRequest(105L, new BigDecimal("20.00"));

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private PaymentProcessor paymentProcessor;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(paymentRepository, new PaymentMapperImpl(), paymentProcessor);
    }

    @Test
    void create_savesPendingPaymentAndStartsProcessing() {
        stubInsert();

        PaymentDto created = paymentService.create(REQUEST, USER_ID);

        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).insert(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(created.id()).isEqualTo(PAYMENT_ID);
        assertThat(created.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(created.timestamp()).isNotNull();
        verify(paymentProcessor).processAsync(PAYMENT_ID);
    }

    @Test
    void create_whenProcessorIsOverloaded_stillReturnsPendingPayment() {
        stubInsert();
        doThrow(new TaskRejectedException("queue is full")).when(paymentProcessor).processAsync(PAYMENT_ID);

        assertThat(paymentService.create(REQUEST, USER_ID).status()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void create_whenOrderHasActivePayment_throwsDuplicate() {
        when(paymentRepository.insert(any(Payment.class))).thenThrow(new DuplicateKeyException("duplicate"));

        assertThatThrownBy(() -> paymentService.create(REQUEST, USER_ID))
                .isInstanceOf(DuplicateEntityException.class)
                .hasMessageContaining("105");
        verifyNoInteractions(paymentProcessor);
    }

    @Test
    void getById_returnsPayment() {
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.of(payment()));

        assertThat(paymentService.getById(PAYMENT_ID).orderId()).isEqualTo(105L);
    }

    @Test
    void getById_whenMissing_throwsNotFound() {
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getById(PAYMENT_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getAll_passesFilterAndMapsPage() {
        PaymentFilter filter = new PaymentFilter(USER_ID, 105L, PaymentStatus.SUCCESS);
        Pageable pageable = PageRequest.of(0, 20);
        when(paymentRepository.findAllByFilter(filter, pageable))
                .thenReturn(new PageImpl<>(List.of(payment()), pageable, 1));

        Page<PaymentDto> page = paymentService.getAll(filter, pageable);

        assertThat(page.getContent()).singleElement()
                .satisfies(dto -> assertThat(dto.id()).isEqualTo(PAYMENT_ID));
    }

    @Test
    void getUserSummary_returnsSumOfUser() {
        when(paymentRepository.sumSuccessful(USER_ID, FROM, TO)).thenReturn(new BigDecimal("30.00"));

        assertThat(paymentService.getUserSummary(USER_ID, FROM, TO))
                .isEqualTo(new PaymentSummaryDto(USER_ID, FROM, TO, new BigDecimal("30.00")));
    }

    @Test
    void getTotalSummary_returnsSumOfAllUsers() {
        when(paymentRepository.sumSuccessful(null, FROM, TO)).thenReturn(new BigDecimal("99.00"));

        assertThat(paymentService.getTotalSummary(FROM, TO))
                .isEqualTo(new PaymentSummaryDto(null, FROM, TO, new BigDecimal("99.00")));
    }

    @Test
    void summary_withInvalidRange_throws() {
        assertThatThrownBy(() -> paymentService.getTotalSummary(TO, FROM))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> paymentService.getUserSummary(USER_ID, FROM, FROM))
                .isInstanceOf(InvalidRequestException.class);
        verifyNoInteractions(paymentRepository);
    }

    private void stubInsert() {
        when(paymentRepository.insert(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(PAYMENT_ID);
            return payment;
        });
    }

    private static Payment payment() {
        Payment payment = new Payment();
        payment.setId(PAYMENT_ID);
        payment.setOrderId(105L);
        payment.setUserId(USER_ID);
        return payment;
    }
}
