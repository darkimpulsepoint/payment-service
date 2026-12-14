package by.darkimpulsepoint.paymentservice.integration;

import by.darkimpulsepoint.paymentservice.dto.CreatePaymentRequest;
import by.darkimpulsepoint.paymentservice.dto.PageResponse;
import by.darkimpulsepoint.paymentservice.dto.PaymentDto;
import by.darkimpulsepoint.paymentservice.dto.PaymentSummaryDto;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import by.darkimpulsepoint.paymentservice.exception.ApiError;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentControllerIntegrationTest extends AbstractIntegrationTest {

    private static final String PAYMENTS = "/api/payments";
    private static final Instant DECEMBER = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant JANUARY = Instant.parse("2027-01-01T00:00:00Z");
    private static final String RANGE = "?from=" + DECEMBER + "&to=" + JANUARY;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void create_returns202WithPendingPaymentOfTokenOwner() {
        ResponseEntity<PaymentDto> response = user(7L).post().uri(PAYMENTS)
                .body(new CreatePaymentRequest(105L, new BigDecimal("20.50")))
                .retrieve().toEntity(PaymentDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        PaymentDto payment = response.getBody();
        assertThat(payment.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(payment.userId()).isEqualTo(7L);
        assertThat(payment.orderId()).isEqualTo(105L);
        assertThat(payment.paymentAmount()).isEqualByComparingTo("20.50");
        assertThat(response.getHeaders().getLocation()).hasPath(PAYMENTS + "/" + payment.id());
    }

    @Test
    void create_withInvalidBody_returns400() {
        ResponseEntity<ApiError> response = user(7L).post().uri(PAYMENTS)
                .body(new CreatePaymentRequest(null, new BigDecimal("-1.001")))
                .retrieve().toEntity(ApiError.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().validationErrors()).containsOnlyKeys("orderId", "paymentAmount");
        assertThat(paymentRepository.count()).isZero();
    }

    @Test
    void create_forPaidOrder_returns409_butAfterFailedPaymentIsAllowed() {
        save(7L, 105L, PaymentStatus.SUCCESS, "20.00", DECEMBER);
        save(7L, 106L, PaymentStatus.FAILED, "20.00", DECEMBER);

        assertThat(pay(105L)).isEqualTo(HttpStatus.CONFLICT);
        assertThat(pay(106L)).isEqualTo(HttpStatus.ACCEPTED);
    }

    @Test
    void create_asAdminWithoutUserId_returns403() {
        ResponseEntity<ApiError> response = admin().post().uri(PAYMENTS)
                .body(new CreatePaymentRequest(105L, new BigDecimal("20.00")))
                .retrieve().toEntity(ApiError.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void requests_withoutValidAccessToken_return401() {
        for (RestClient client : List.of(anonymous(), withToken(refreshToken(7L)), withToken(forgedAdminToken()))) {
            assertThat(client.get().uri(PAYMENTS).retrieve().toEntity(ApiError.class).getStatusCode())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }
    }

    @Test
    void getById_isAllowedToOwnerAndAdminOnly() {
        String uri = PAYMENTS + "/" + save(7L, 105L, PaymentStatus.SUCCESS, "20.00", DECEMBER).getId();

        assertThat(status(user(7L), uri)).isEqualTo(HttpStatus.OK);
        assertThat(status(admin(), uri)).isEqualTo(HttpStatus.OK);
        assertThat(status(user(8L), uri)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(admin(), PAYMENTS + "/unknown")).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getAll_forUser_ignoresForeignUserId() {
        save(7L, 1L, PaymentStatus.SUCCESS, "10.00", DECEMBER);
        save(8L, 2L, PaymentStatus.SUCCESS, "20.00", DECEMBER);

        assertThat(orderIds(user(7L), "?userId=8")).containsExactly(1L);
        assertThat(orderIds(user(7L), "?orderId=2")).isEmpty();
    }

    @Test
    void getAll_forAdmin_appliesFiltersNewestFirst() {
        save(7L, 1L, PaymentStatus.FAILED, "10.00", DECEMBER);
        save(7L, 1L, PaymentStatus.SUCCESS, "10.00", DECEMBER.plusSeconds(60));
        save(8L, 2L, PaymentStatus.SUCCESS, "20.00", DECEMBER.plusSeconds(120));

        assertThat(orderIds(admin(), "")).containsExactly(2L, 1L, 1L);
        assertThat(orderIds(admin(), "?userId=7")).containsExactly(1L, 1L);
        assertThat(orderIds(admin(), "?orderId=1&status=SUCCESS")).containsExactly(1L);
        assertThat(status(admin(), PAYMENTS + "?status=UNKNOWN")).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void summaries_sumOnlySuccessfulPaymentsInRange() {
        save(7L, 1L, PaymentStatus.SUCCESS, "10.10", DECEMBER);
        save(7L, 2L, PaymentStatus.SUCCESS, "0.20", JANUARY.minusMillis(1));
        save(7L, 3L, PaymentStatus.FAILED, "100.00", DECEMBER);
        save(7L, 4L, PaymentStatus.SUCCESS, "1000.00", JANUARY);
        save(8L, 5L, PaymentStatus.SUCCESS, "5.00", DECEMBER);

        assertThat(total(user(7L), "/users/7/summary")).isEqualByComparingTo("10.30");
        assertThat(total(admin(), "/users/8/summary")).isEqualByComparingTo("5.00");
        assertThat(total(admin(), "/users/99/summary")).isEqualByComparingTo("0");
        assertThat(total(admin(), "/summary")).isEqualByComparingTo("15.30");
    }

    @Test
    void summaries_checkAccessAndRange() {
        assertThat(status(user(8L), PAYMENTS + "/users/7/summary" + RANGE)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(user(7L), PAYMENTS + "/summary" + RANGE)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(admin(), PAYMENTS + "/summary")).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(status(admin(), PAYMENTS + "/summary?from=" + JANUARY + "&to=" + DECEMBER))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void liquibase_createsCollectionWithIndexes() {
        List<String> indexes = mongoTemplate.getCollection("payments").listIndexes()
                .map(index -> index.getString("name")).into(new ArrayList<>());

        assertThat(indexes).contains("idx_payments_user_id_timestamp", "idx_payments_order_id",
                "idx_payments_status_timestamp", "uq_payments_active_order_id", "idx_payments_unsent_timestamp");
    }

    @Test
    void document_hasRequiredStructure() {
        save(7L, 105L, PaymentStatus.SUCCESS, "20.00", DECEMBER);

        Document stored = mongoTemplate.getCollection("payments").find().first();

        assertThat(stored).containsOnlyKeys(
                "_id", "order_id", "user_id", "status", "timestamp", "payment_amount", "event_sent", "_class");
        assertThat(Map.copyOf(stored)).containsEntry("order_id", 105L).containsEntry("status", "SUCCESS");
    }

    /** The event is marked as sent, so the background job does not touch the payment. */
    private Payment save(Long userId, Long orderId, PaymentStatus status, String amount, Instant timestamp) {
        Payment payment = new Payment();
        payment.setUserId(userId);
        payment.setOrderId(orderId);
        payment.setStatus(status);
        payment.setPaymentAmount(new BigDecimal(amount));
        payment.setTimestamp(timestamp);
        payment.setEventSent(true);
        return paymentRepository.insert(payment);
    }

    private HttpStatus pay(Long orderId) {
        return (HttpStatus) user(7L).post().uri(PAYMENTS)
                .body(new CreatePaymentRequest(orderId, new BigDecimal("20.00")))
                .retrieve().toBodilessEntity().getStatusCode();
    }

    private static HttpStatus status(RestClient client, String uri) {
        return (HttpStatus) client.get().uri(uri).retrieve().toBodilessEntity().getStatusCode();
    }

    private static List<Long> orderIds(RestClient client, String query) {
        return client.get().uri(PAYMENTS + query).retrieve()
                .body(new ParameterizedTypeReference<PageResponse<PaymentDto>>() {
                })
                .content().stream().map(PaymentDto::orderId).toList();
    }

    private static BigDecimal total(RestClient client, String path) {
        return client.get().uri(PAYMENTS + path + RANGE).retrieve().body(PaymentSummaryDto.class).total();
    }
}
