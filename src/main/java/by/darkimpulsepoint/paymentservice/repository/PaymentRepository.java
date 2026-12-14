package by.darkimpulsepoint.paymentservice.repository;

import by.darkimpulsepoint.paymentservice.entity.Payment;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface PaymentRepository extends MongoRepository<Payment, String>, PaymentRepositoryCustom {

    List<Payment> findTop100ByEventSentFalseAndTimestampBeforeOrderByTimestamp(Instant before);
}
