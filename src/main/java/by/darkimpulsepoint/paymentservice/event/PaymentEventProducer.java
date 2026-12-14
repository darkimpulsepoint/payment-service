package by.darkimpulsepoint.paymentservice.event;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventProducer {

    private final KafkaTemplate<String, PaymentEvent> kafkaTemplate;
    private final String topic;

    public PaymentEventProducer(KafkaTemplate<String, PaymentEvent> kafkaTemplate,
                                @Value("${kafka.topics.create-payment}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    /**
     * Waits for the acknowledgement of the broker, an exception means the event must be sent again.
     * The key is the order id, so events of one order keep their order.
     */
    public void send(PaymentEvent event) {
        kafkaTemplate.send(topic, event.orderId().toString(), event).join();
    }
}
