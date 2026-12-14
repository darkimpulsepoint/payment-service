package by.darkimpulsepoint.paymentservice.client;

import by.darkimpulsepoint.paymentservice.exception.RandomNumberUnavailableException;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RandomNumberClientTest {

    @RegisterExtension
    private static final WireMockExtension API = WireMockExtension.newInstance().build();

    private RandomNumberClient client;

    @BeforeEach
    void setUp() {
        client = new RandomNumberClient(RestClient.create(), new RandomNumberProperties(
                URI.create(API.baseUrl() + "/integers/?num=1"), Duration.ofSeconds(1), Duration.ofSeconds(1)));
    }

    @Test
    void getRandomNumber_readsPlainText() {
        API.stubFor(get(anyUrl()).willReturn(ok("42\n")));

        assertThat(client.getRandomNumber()).isEqualTo(42);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Error: quota exceeded"})
    void getRandomNumber_withUnexpectedAnswer_throws(String body) {
        API.stubFor(get(anyUrl()).willReturn(ok(body)));

        assertThatThrownBy(() -> client.getRandomNumber()).isInstanceOf(RandomNumberUnavailableException.class);
    }

    @Test
    void getRandomNumber_whenApiFails_throws() {
        API.stubFor(get(anyUrl()).willReturn(serverError()));

        assertThatThrownBy(() -> client.getRandomNumber()).isInstanceOf(RandomNumberUnavailableException.class);
    }
}
