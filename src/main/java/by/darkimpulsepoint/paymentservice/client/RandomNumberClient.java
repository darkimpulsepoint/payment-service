package by.darkimpulsepoint.paymentservice.client;

import by.darkimpulsepoint.paymentservice.exception.RandomNumberUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@RequiredArgsConstructor
public class RandomNumberClient {

    private final RestClient randomNumberRestClient;
    private final RandomNumberProperties properties;

    public int getRandomNumber() {
        String body;
        try {
            body = randomNumberRestClient.get().uri(properties.url()).retrieve().body(String.class);
        } catch (RestClientException ex) {
            throw new RandomNumberUnavailableException("Random number API failed", ex);
        }
        if (body == null) {
            throw new RandomNumberUnavailableException("Random number API returned an empty body", null);
        }
        try {
            return Integer.parseInt(body.strip());
        } catch (NumberFormatException ex) {
            throw new RandomNumberUnavailableException("Random number API returned not a number", ex);
        }
    }
}
