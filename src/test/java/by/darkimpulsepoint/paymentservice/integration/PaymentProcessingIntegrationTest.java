package by.darkimpulsepoint.paymentservice.integration;

import by.darkimpulsepoint.paymentservice.dto.CreatePaymentRequest;
import by.darkimpulsepoint.paymentservice.dto.PaymentDto;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class PaymentProcessingIntegrationTest extends AbstractIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    private JsonMapper jsonMapper;

    @ParameterizedTest
    @CsvSource({"42, SUCCESS", "7, FAILED"})
    void payment_isCompletedByRandomNumberAndSentToKafka(String number, PaymentStatus expected) {
        stubRandomNumber(number + "\n");

        String id = pay();

        awaitCompleted(id, expected);
        ConsumerRecord<String, String> message = readEvent(id);
        JsonNode event = jsonMapper.readTree(message.value());
        assertThat(message.key()).isEqualTo("105");
        assertThat(event.get("eventType").asString()).isEqualTo("CREATE_PAYMENT");
        assertThat(event.get("status").asString()).isEqualTo(expected.name());
        assertThat(event.get("orderId").asLong()).isEqualTo(105L);
        assertThat(event.get("userId").asLong()).isEqualTo(7L);
        assertThat(event.get("paymentAmount").decimalValue()).isEqualByComparingTo("20.50");
    }

    @Test
    void payment_whenRandomNumberApiIsDown_staysPendingAndIsRecovered() {
        RANDOM_API.stubFor(get(urlPathEqualTo(RANDOM_PATH)).willReturn(aResponse().withStatus(503)));

        String id = pay();

        await().atMost(TIMEOUT).untilAsserted(() ->
                RANDOM_API.verify(getRequestedFor(urlPathEqualTo(RANDOM_PATH))));
        assertThat(find(id).getStatus()).isEqualTo(PaymentStatus.PENDING);

        stubRandomNumber("10");
        awaitCompleted(id, PaymentStatus.SUCCESS);
    }

    private String pay() {
        return user(7L).post().uri("/api/payments")
                .body(new CreatePaymentRequest(105L, new BigDecimal("20.50")))
                .retrieve().body(PaymentDto.class).id();
    }

    private Payment find(String id) {
        return paymentRepository.findById(id).orElseThrow();
    }

    private void awaitCompleted(String id, PaymentStatus status) {
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(find(id).getStatus()).isEqualTo(status);
            assertThat(find(id).isEventSent()).isTrue();
        });
    }

    private static ConsumerRecord<String, String> readEvent(String paymentId) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, String> consumer =
                     new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of("create-payment"));
            return await().atMost(TIMEOUT).until(() -> {
                for (ConsumerRecord<String, String> message : consumer.poll(Duration.ofMillis(500))) {
                    if (message.value().contains(paymentId)) {
                        return message;
                    }
                }
                return null;
            }, message -> message != null);
        }
    }
}
