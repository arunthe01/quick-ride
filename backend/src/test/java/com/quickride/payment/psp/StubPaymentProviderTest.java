package com.quickride.payment.psp;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class StubPaymentProviderTest {

    private final StubPaymentProvider provider = new StubPaymentProvider();

    @Test
    void createsStubReferenceWithoutClientSecret() {
        PspIntent intent = provider.createPaymentIntent("pay-1", "trip-1", new BigDecimal("12.60"), "USD");

        assertThat(intent.stub()).isTrue();
        assertThat(intent.pspReference()).startsWith("STUB-");
        assertThat(intent.clientSecret()).isNull();
    }

    @Test
    void syncAlwaysCompletes() {
        PspPaymentStatus status = provider.syncPayment("STUB-ABC123");

        assertThat(status).isEqualTo(PspPaymentStatus.COMPLETED);
    }

    @Test
    void providerMetadata() {
        assertThat(provider.providerName()).isEqualTo("stub");
        assertThat(provider.isStub()).isTrue();
    }
}
