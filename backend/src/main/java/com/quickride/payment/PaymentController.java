package com.quickride.payment;

import com.quickride.payment.dto.PaymentDto;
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

    @GetMapping("/config")
    public ResponseEntity<PaymentDto.ConfigResponse> getConfig() {
        return ResponseEntity.ok(paymentService.getConfig());
    }

    @PostMapping("/intent")
    public ResponseEntity<PaymentDto.IntentResponse> createIntent(
            @Valid @RequestBody PaymentDto.CreateIntentRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.createPaymentIntent(request, idempotencyKey));
    }

    @PostMapping("/{id}/sync")
    public ResponseEntity<PaymentDto.PaymentResponse> syncPayment(@PathVariable String id) {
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
        return ResponseEntity.ok(paymentService.getPayment(id));
    }
}
