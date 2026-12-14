package by.darkimpulsepoint.paymentservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    private static final int PARTITIONS = 3;

    @Bean
    public NewTopic createPaymentTopic(@Value("${kafka.topics.create-payment}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).build();
    }
}
