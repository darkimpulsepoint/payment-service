package by.darkimpulsepoint.paymentservice.integration;

import by.darkimpulsepoint.paymentservice.repository.PaymentRepository;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class AbstractIntegrationTest {

    protected static final String RANDOM_PATH = "/integers/";

    protected static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:4.2.1"));
    private static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:8"));

    /** Plays the random number API. */
    protected static final WireMockServer RANDOM_API = new WireMockServer(wireMockConfig().dynamicPort());
    /** Plays the JWKS endpoint of auth-service. */
    private static final WireMockServer JWKS = new WireMockServer(wireMockConfig().dynamicPort());

    private static final RSAKey SIGNING_KEY = generateKey();

    static {
        MONGO.start();
        KAFKA.start();
        RANDOM_API.start();
        JWKS.start();
        JWKS.stubFor(get(urlPathEqualTo("/.well-known/jwks.json")).willReturn(aResponse()
                .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .withBody(new JWKSet(SIGNING_KEY.toPublicJWK()).toString())));
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", () -> MONGO.getConnectionString() + "/payment_service");
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("security.jwt.jwk-set-uri", () -> JWKS.baseUrl() + "/.well-known/jwks.json");
        registry.add("random-number.url", () -> RANDOM_API.baseUrl() + RANDOM_PATH + "?num=1");
        registry.add("random-number.read-timeout", () -> "1s");
        registry.add("payment.recovery.interval", () -> "1s");
        registry.add("payment.recovery.min-age", () -> "2s");
    }

    @Value("${local.server.port}")
    private int port;

    @Autowired
    protected PaymentRepository paymentRepository;

    @BeforeEach
    void cleanState() {
        paymentRepository.deleteAll();
        RANDOM_API.resetAll();
        stubRandomNumber("42\n");
    }

    protected static void stubRandomNumber(String body) {
        RANDOM_API.stubFor(get(urlPathEqualTo(RANDOM_PATH)).willReturn(aResponse()
                .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_PLAIN_VALUE)
                .withBody(body)));
    }

    protected RestClient anonymous() {
        return RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> {
                })
                .build();
    }

    protected RestClient admin() {
        return withToken(token(null, "ADMIN", "access", SIGNING_KEY));
    }

    protected RestClient user(Long userId) {
        return withToken(token(userId, "USER", "access", SIGNING_KEY));
    }

    protected RestClient withToken(String token) {
        return anonymous().mutate().defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token).build();
    }

    protected static String refreshToken(Long userId) {
        return token(userId, "USER", "refresh", SIGNING_KEY);
    }

    /** Looks like a valid token, but is signed with a key that auth-service does not have. */
    protected static String forgedAdminToken() {
        return token(null, "ADMIN", "access", generateKey());
    }

    private static String token(Long userId, String role, String type, RSAKey key) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("auth-service")
                .subject(userId == null ? "admin" : "user-" + userId)
                .issuedAt(now.minusSeconds(1))
                .expiresAt(now.plus(Duration.ofMinutes(15)))
                .claim("role", role)
                .claim("type", type);
        if (userId != null) {
            claims.claim("userId", userId);
        }
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test-key").algorithm(JWSAlgorithm.RS256).generate();
        } catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
