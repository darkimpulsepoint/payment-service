package by.darkimpulsepoint.paymentservice.client;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "random-number")
public record RandomNumberProperties(
        /** Must answer with one integer as plain text. */
        @NotNull
        URI url,

        @NotNull
        Duration connectTimeout,

        @NotNull
        Duration readTimeout) {
}
