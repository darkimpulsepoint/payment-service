package by.darkimpulsepoint.paymentservice.controller;

import by.darkimpulsepoint.paymentservice.dto.CreatePaymentRequest;
import by.darkimpulsepoint.paymentservice.dto.PageResponse;
import by.darkimpulsepoint.paymentservice.dto.PaymentDto;
import by.darkimpulsepoint.paymentservice.dto.PaymentFilter;
import by.darkimpulsepoint.paymentservice.dto.PaymentSummaryDto;
import by.darkimpulsepoint.paymentservice.entity.PaymentStatus;
import by.darkimpulsepoint.paymentservice.security.SecurityUtils;
import by.darkimpulsepoint.paymentservice.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.Instant;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    @PostMapping
    public ResponseEntity<PaymentDto> create(@Valid @RequestBody CreatePaymentRequest request) {
        PaymentDto created = paymentService.create(request, SecurityUtils.getCurrentUserId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.accepted().location(location).body(created);
    }

    // the owner is known only after the payment is loaded
    @PostAuthorize("hasRole('ADMIN') or @access.isOwner(returnObject.body.userId())")
    @GetMapping("/{id}")
    public ResponseEntity<PaymentDto> getById(@PathVariable("id") String id) {
        return ResponseEntity.ok(paymentService.getById(id));
    }

    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    @GetMapping
    public ResponseEntity<PageResponse<PaymentDto>> getAll(
            @RequestParam(name = "userId", required = false) Long userId,
            @RequestParam(name = "orderId", required = false) Long orderId,
            @RequestParam(name = "status", required = false) PaymentStatus status,
            @PageableDefault(size = 20, sort = "timestamp", direction = Sort.Direction.DESC) Pageable pageable) {
        // a USER sees only their own payments, whatever userId is in the request
        Long visibleUserId = SecurityUtils.isAdmin() ? userId : SecurityUtils.getCurrentUserId();
        PaymentFilter filter = new PaymentFilter(visibleUserId, orderId, status);
        return ResponseEntity.ok(PageResponse.from(paymentService.getAll(filter, pageable)));
    }

    @PreAuthorize("hasRole('ADMIN') or @access.isOwner(#userId)")
    @GetMapping("/users/{userId}/summary")
    public ResponseEntity<PaymentSummaryDto> getUserSummary(
            @PathVariable("userId") Long userId,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return ResponseEntity.ok(paymentService.getUserSummary(userId, from, to));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/summary")
    public ResponseEntity<PaymentSummaryDto> getTotalSummary(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return ResponseEntity.ok(paymentService.getTotalSummary(from, to));
    }
}
