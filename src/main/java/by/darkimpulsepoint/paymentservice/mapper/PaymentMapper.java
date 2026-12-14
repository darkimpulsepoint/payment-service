package by.darkimpulsepoint.paymentservice.mapper;

import by.darkimpulsepoint.paymentservice.dto.CreatePaymentRequest;
import by.darkimpulsepoint.paymentservice.dto.PaymentDto;
import by.darkimpulsepoint.paymentservice.entity.Payment;
import by.darkimpulsepoint.paymentservice.event.PaymentEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PaymentMapper {

    PaymentDto toDto(Payment payment);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "eventSent", ignore = true)
    Payment toEntity(CreatePaymentRequest request, Long userId, Instant timestamp);

    @Mapping(target = "eventType", constant = PaymentEvent.CREATE_PAYMENT)
    @Mapping(target = "paymentId", source = "id")
    PaymentEvent toEvent(Payment payment);
}
