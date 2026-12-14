package by.darkimpulsepoint.paymentservice.repository;

import by.darkimpulsepoint.paymentservice.dto.PaymentFilter;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;
import static org.springframework.data.mongodb.core.query.Update.update;

// names are properties of Payment, Spring Data translates them to fields of the document
@RequiredArgsConstructor
public class PaymentRepositoryCustomImpl implements PaymentRepositoryCustom {

    private static final String ID = "id";
    private static final String USER_ID = "userId";
    private static final String ORDER_ID = "orderId";
    private static final String STATUS = "status";
    private static final String TIMESTAMP = "timestamp";
    private static final String PAYMENT_AMOUNT = "paymentAmount";
    private static final String EVENT_SENT = "eventSent";

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<Payment> findAllByFilter(PaymentFilter filter, Pageable pageable) {
        Criteria criteria = new Criteria();
        if (filter.userId() != null) {
            criteria.and(USER_ID).is(filter.userId());
        }
        if (filter.orderId() != null) {
            criteria.and(ORDER_ID).is(filter.orderId());
        }
        if (filter.status() != null) {
            criteria.and(STATUS).is(filter.status());
        }
        List<Payment> payments = mongoTemplate.find(query(criteria).with(pageable), Payment.class);
        return PageableExecutionUtils.getPage(payments, pageable,
                () -> mongoTemplate.count(query(criteria), Payment.class));
    }

    @Override
    public BigDecimal sumSuccessful(Long userId, Instant from, Instant to) {
        Criteria criteria = where(STATUS).is(PaymentStatus.SUCCESS).and(TIMESTAMP).gte(from).lt(to);
        if (userId != null) {
            criteria.and(USER_ID).is(userId);
        }
        Aggregation pipeline = Aggregation.newAggregation(
                Aggregation.match(criteria),
                Aggregation.group().sum(PAYMENT_AMOUNT).as("total"));
        Total result = mongoTemplate.aggregate(pipeline, Payment.class, Total.class).getUniqueMappedResult();
        return result == null ? BigDecimal.ZERO : result.total();
    }

    @Override
    public Optional<Payment> completePending(String id, PaymentStatus status) {
        Query pending = query(where(ID).is(id).and(STATUS).is(PaymentStatus.PENDING));
        return Optional.ofNullable(mongoTemplate.findAndModify(pending, update(STATUS, status),
                FindAndModifyOptions.options().returnNew(true), Payment.class));
    }

    @Override
    public void markEventSent(String id) {
        mongoTemplate.updateFirst(query(where(ID).is(id)), Update.update(EVENT_SENT, true), Payment.class);
    }

    private record Total(BigDecimal total) {
    }
}
