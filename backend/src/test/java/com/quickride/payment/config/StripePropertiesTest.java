package com.quickride.payment.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StripePropertiesTest {

    @Test
    void notConfiguredWhenSecretMissing() {
        StripeProperties props = new StripeProperties();
        props.setSecretKey("");
        assertThat(props.isConfigured()).isFalse();
    }

    @Test
    void configuredWhenSecretPresent() {
        StripeProperties props = new StripeProperties();
        props.setSecretKey("sk_test_example");
        assertThat(props.isConfigured()).isTrue();
    }
}
