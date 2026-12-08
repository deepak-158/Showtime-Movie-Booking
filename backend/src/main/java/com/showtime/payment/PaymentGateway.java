package com.showtime.payment;

import java.math.BigDecimal;

/** Port for taking money. Booking code depends on this interface, never on a specific provider. */
public interface PaymentGateway {

    PaymentResult charge(String orderReference, BigDecimal amount, String method);

    record PaymentResult(boolean success, String reference, String message) {}
}
