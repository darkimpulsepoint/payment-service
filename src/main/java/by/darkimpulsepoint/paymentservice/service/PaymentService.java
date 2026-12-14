package by.darkimpulsepoint.paymentservice.service;

import by.darkimpulsepoint.paymentservice.dto.CreatePaymentRequest;
import by.darkimpulsepoint.paymentservice.dto.PaymentDto;
import by.darkimpulsepoint.paymentservice.dto.PaymentFilter;
import by.darkimpulsepoint.paymentservice.dto.PaymentSummaryDto;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.exception.DuplicateEntityException;
import by.darkimpulsepoint.paymentservice.exception.InvalidRequestException;
import by.darkimpulsepoint.paymentservice.exception.ResourceNotFoundException;
import by.darkimpulsepoint.paymentservice.mapper.PaymentMapper;
import by.darkimpulsepoint.paymentservice.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentMapper paymentMapper;
    private final PaymentProcessor paymentProcessor;

    /** Saves a PENDING payment, its final status is set in the background. */
    public PaymentDto create(CreatePaymentRequest request, Long userId) {
        // MongoDB keeps milliseconds, so the answer shows the same time as later reads
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Payment payment;
        try {
            payment = paymentRepository.insert(paymentMapper.toEntity(request, userId, now));
        } catch (DuplicateKeyException _) {
            throw new DuplicateEntityException(
                    "Order " + request.orderId() + " already has a pending or successful payment");
        }
        PaymentDto created = paymentMapper.toDto(payment);
        try {
            paymentProcessor.processAsync(payment.getId());
        } catch (TaskRejectedException _) {
            // the payment is already saved, PaymentRecoveryJob will process it
            log.warn("Too many payments in progress, payment {} is postponed", payment.getId());
        }
        return created;
    }

    public PaymentDto getById(String id) {
        return paymentRepository.findById(id)
                .map(paymentMapper::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("Payment with id " + id + " not found"));
    }

    public Page<PaymentDto> getAll(PaymentFilter filter, Pageable pageable) {
        return paymentRepository.findAllByFilter(filter, pageable).map(paymentMapper::toDto);
    }

    public PaymentSummaryDto getUserSummary(Long userId, Instant from, Instant to) {
        return summary(userId, from, to);
    }

    public PaymentSummaryDto getTotalSummary(Instant from, Instant to) {
        return summary(null, from, to);
    }

    private PaymentSummaryDto summary(Long userId, Instant from, Instant to) {
        if (!from.isBefore(to)) {
            throw new InvalidRequestException("from must be before to");
        }
        return new PaymentSummaryDto(userId, from, to, paymentRepository.sumSuccessful(userId, from, to));
    }
}
