package com.quickride.payment.psp;

public record PspIntent(String pspReference, String clientSecret, boolean stub) {}
