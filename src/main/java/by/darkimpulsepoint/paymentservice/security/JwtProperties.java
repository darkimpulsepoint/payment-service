package by.darkimpulsepoint.paymentservice.security;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(
        /** JWKS endpoint of auth-service with the public keys of tokens. */
        @NotBlank
        String jwkSetUri,

        @NotBlank
        String issuer) {
}
