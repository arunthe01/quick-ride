package com.quickride.payment;

import com.quickride.auth.AuthContext;
import com.quickride.auth.ForbiddenException;
import com.quickride.auth.UserRole;
import com.quickride.payment.dto.PaymentDto;
import com.quickride.trip.Trip;
import com.quickride.trip.TripAuthorization;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final TripAuthorization tripAuthorization;

    @GetMapping("/config")
    public ResponseEntity<PaymentDto.ConfigResponse> getConfig() {
        return ResponseEntity.ok(paymentService.getConfig());
    }

    @PostMapping("/intent")
    public ResponseEntity<PaymentDto.IntentResponse> createIntent(
            @Valid @RequestBody PaymentDto.CreateIntentRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        var user = AuthContext.requireUser();
        if (user.role() != UserRole.RIDER) {
            throw new ForbiddenException("Rider access required");
        }
        Trip trip = tripAuthorization.loadTrip(request.getTripId());
        tripAuthorization.requireRider(trip, user.userId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.createPaymentIntent(request, idempotencyKey));
    }

    @PostMapping("/{id}/sync")
    public ResponseEntity<PaymentDto.PaymentResponse> syncPayment(@PathVariable String id) {
        authorizeAndGetPayment(id);
        return ResponseEntity.ok(paymentService.syncPayment(id));
    }

    @PostMapping("/webhook/stripe")
    public ResponseEntity<String> stripeWebhook(
            HttpServletRequest request,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature) throws IOException {
        String payload = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        paymentService.handleStripeWebhook(payload, signature);
        return ResponseEntity.ok("ok");
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentDto.PaymentResponse> getPayment(@PathVariable String id) {
        return ResponseEntity.ok(authorizeAndGetPayment(id));
    }

    private PaymentDto.PaymentResponse authorizeAndGetPayment(String paymentId) {
        var user = AuthContext.requireUser();
        PaymentDto.PaymentResponse payment = paymentService.getPayment(paymentId);
        Trip trip = tripAuthorization.loadTrip(payment.getTripId());
        tripAuthorization.requireParticipant(trip, user);
        return payment;
    }
}
