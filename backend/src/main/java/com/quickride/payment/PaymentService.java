package com.quickride.payment;

import com.quickride.common.domain.PaymentStatus;
import com.quickride.common.domain.TripStatus;
import com.quickride.common.exception.ConflictException;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.common.idempotency.IdempotencyService;
import com.quickride.notification.NotificationService;
import com.quickride.payment.config.StripeProperties;
import com.quickride.payment.dto.PaymentDto;
import com.quickride.payment.psp.PaymentServiceProvider;
import com.quickride.payment.psp.PspIntent;
import com.quickride.payment.psp.PspPaymentStatus;
import com.quickride.trip.Trip;
import com.quickride.trip.TripRepository;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final TripRepository tripRepository;
    private final IdempotencyService idempotencyService;
    private final NotificationService notificationService;
    private final PaymentServiceProvider paymentProvider;
    private final StripeProperties stripeProperties;

    @Transactional(readOnly = true)
    public PaymentDto.ConfigResponse getConfig() {
        PaymentDto.ConfigResponse config = new PaymentDto.ConfigResponse();
        config.setProvider(paymentProvider.providerName());
        config.setStub(paymentProvider.isStub());
        config.setPublishableKey(stripeProperties.getPublishableKey());
        return config;
    }

    @Transactional
    public PaymentDto.IntentResponse createPaymentIntent(PaymentDto.CreateIntentRequest request, String idempotencyKey) {
        return idempotencyService.execute(idempotencyKey, "PAYMENT_INTENT", PaymentDto.IntentResponse.class, () -> {
            if (idempotencyKey != null) {
                paymentRepository.findByIdempotencyKey(idempotencyKey).ifPresent(p -> {
                    throw new ConflictException("Payment already exists for idempotency key");
                });
            }

            Trip trip = tripRepository.findById(request.getTripId())
                    .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + request.getTripId()));

            if (trip.getStatus() != TripStatus.COMPLETED) {
                throw new ConflictException("Trip must be completed before payment");
            }
            if (trip.getFareAmount() == null) {
                throw new ConflictException("Trip fare not calculated");
            }

            paymentRepository.findByTripId(trip.getId()).ifPresent(p -> {
                throw new ConflictException("Payment already exists for trip");
            });

            Payment payment = Payment.builder()
                    .tripId(trip.getId())
                    .amount(trip.getFareAmount())
                    .paymentMethod(paymentProvider.providerName().toUpperCase())
                    .status(PaymentStatus.PROCESSING)
                    .idempotencyKey(idempotencyKey)
                    .build();
            payment = paymentRepository.save(payment);

            PspIntent pspIntent = paymentProvider.createPaymentIntent(
                    payment.getId(), trip.getId(), trip.getFareAmount(), payment.getCurrency());

            payment.setPspReference(pspIntent.pspReference());
            payment = paymentRepository.save(payment);

            PaymentDto.IntentResponse response = new PaymentDto.IntentResponse();
            response.setPaymentId(payment.getId());
            response.setTripId(trip.getId());
            response.setAmount(payment.getAmount());
            response.setCurrency(payment.getCurrency());
            response.setProvider(paymentProvider.providerName());
            response.setStub(pspIntent.stub());
            response.setClientSecret(pspIntent.clientSecret());
            response.setPublishableKey(stripeProperties.getPublishableKey());
            return response;
        });
    }

    @Transactional
    public PaymentDto.PaymentResponse syncPayment(String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        if (payment.getPspReference() == null) {
            throw new ConflictException("Payment has no PSP reference");
        }

        applyPspStatus(payment, paymentProvider.syncPayment(payment.getPspReference()));
        Payment saved = paymentRepository.save(payment);

        if (saved.getStatus() == PaymentStatus.COMPLETED) {
            tripRepository.findById(saved.getTripId()).ifPresent(trip ->
                    notificationService.publishRideUpdate(trip.getRideId(), "PAYMENT_COMPLETED", toResponse(saved)));
            log.info("Payment {} completed via {}", saved.getId(), paymentProvider.providerName());
        }

        return toResponse(saved);
    }

    @Transactional
    public void handleStripeWebhook(String payload, String signatureHeader) {
        if (!stripeProperties.isConfigured()) {
            throw new IllegalStateException("Stripe is not configured");
        }
        if (stripeProperties.getWebhookSecret() == null || stripeProperties.getWebhookSecret().isBlank()) {
            log.warn("Stripe webhook received but webhook secret is not configured");
            return;
        }

        try {
            Event event = Webhook.constructEvent(payload, signatureHeader, stripeProperties.getWebhookSecret());
            if (!"payment_intent.succeeded".equals(event.getType())
                    && !"payment_intent.payment_failed".equals(event.getType())) {
                return;
            }

            PaymentIntent intent = (PaymentIntent) event.getDataObjectDeserializer()
                    .getObject()
                    .orElseThrow(() -> new IllegalStateException("Missing payment intent in webhook"));

            paymentRepository.findByPspReference(intent.getId()).ifPresent(payment -> {
                PspPaymentStatus status = "payment_intent.succeeded".equals(event.getType())
                        ? PspPaymentStatus.COMPLETED
                        : PspPaymentStatus.FAILED;
                applyPspStatus(payment, status);
                paymentRepository.save(payment);
                if (payment.getStatus() == PaymentStatus.COMPLETED) {
                    tripRepository.findById(payment.getTripId()).ifPresent(trip ->
                            notificationService.publishRideUpdate(trip.getRideId(), "PAYMENT_COMPLETED", toResponse(payment)));
                }
            });
        } catch (SignatureVerificationException e) {
            throw new IllegalArgumentException("Invalid Stripe webhook signature", e);
        }
    }

    @Transactional(readOnly = true)
    public PaymentDto.PaymentResponse getPayment(String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        return toResponse(payment);
    }

    private void applyPspStatus(Payment payment, PspPaymentStatus pspStatus) {
        payment.setStatus(switch (pspStatus) {
            case COMPLETED -> PaymentStatus.COMPLETED;
            case FAILED -> PaymentStatus.FAILED;
            case PROCESSING -> PaymentStatus.PROCESSING;
        });
    }

    private PaymentDto.PaymentResponse toResponse(Payment payment) {
        PaymentDto.PaymentResponse response = new PaymentDto.PaymentResponse();
        response.setId(payment.getId());
        response.setTripId(payment.getTripId());
        response.setAmount(payment.getAmount());
        response.setCurrency(payment.getCurrency());
        response.setPaymentMethod(payment.getPaymentMethod());
        response.setStatus(payment.getStatus().name());
        response.setPspReference(payment.getPspReference());
        response.setProvider(paymentProvider.providerName());
        return response;
    }
}
