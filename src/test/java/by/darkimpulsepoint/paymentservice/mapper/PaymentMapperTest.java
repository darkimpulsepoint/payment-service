package by.darkimpulsepoint.paymentservice.mapper;

import by.darkimpulsepoint.paymentservice.dto.CreatePaymentRequest;
import by.darkimpulsepoint.paymentservice.dto.PaymentDto;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import by.darkimpulsepoint.paymentservice.event.PaymentEvent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentMapperTest {

    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");

    private final PaymentMapper mapper = new PaymentMapperImpl();

    @Test
    void toEntity_createsPendingPaymentOfUser() {
        Payment payment = mapper.toEntity(new CreatePaymentRequest(105L, new BigDecimal("20.50")), 7L, NOW);

        assertThat(payment.getId()).isNull();
        assertThat(payment.getOrderId()).isEqualTo(105L);
        assertThat(payment.getUserId()).isEqualTo(7L);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(payment.getTimestamp()).isEqualTo(NOW);
        assertThat(payment.getPaymentAmount()).isEqualByComparingTo("20.50");
        assertThat(payment.isEventSent()).isFalse();
    }

    @Test
    void toDtoAndToEvent_copyAllFields() {
        Payment payment = mapper.toEntity(new CreatePaymentRequest(105L, new BigDecimal("20.50")), 7L, NOW);
        payment.setId("p-1");
        payment.setStatus(PaymentStatus.SUCCESS);

        assertThat(mapper.toDto(payment)).isEqualTo(
                new PaymentDto("p-1", 105L, 7L, PaymentStatus.SUCCESS, NOW, new BigDecimal("20.50")));
        assertThat(mapper.toEvent(payment)).isEqualTo(new PaymentEvent("CREATE_PAYMENT", "p-1", 105L, 7L,
                PaymentStatus.SUCCESS, new BigDecimal("20.50"), NOW));
    }
}
