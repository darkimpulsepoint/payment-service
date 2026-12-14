package by.darkimpulsepoint.paymentservice.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Document("payments")
public class Payment {

    @Id
    private String id;

    @Field("order_id")
    private Long orderId;

    @Field("user_id")
    private Long userId;

    private PaymentStatus status = PaymentStatus.PENDING;

    private Instant timestamp;

    /** Decimal128 keeps money exact and lets the database sum it. */
    @Field(name = "payment_amount", targetType = FieldType.DECIMAL128)
    private BigDecimal paymentAmount;

    /** Whether CREATE_PAYMENT has reached Kafka. Unsent events are found by it and sent again. */
    @Field("event_sent")
    private boolean eventSent;
}
