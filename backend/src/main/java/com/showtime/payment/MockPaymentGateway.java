package com.showtime.payment;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Demo adapter: always succeeds, except method "DECLINE" which lets you test the failure path. */
@Component
public class MockPaymentGateway implements PaymentGateway {

    @Override
    public PaymentResult charge(String orderReference, BigDecimal amount, String method) {
        if ("DECLINE".equalsIgnoreCase(method)) {
            return new PaymentResult(false, null, "Payment was declined. Try another method.");
        }
        return new PaymentResult(true, "PAY-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(), "OK");
    }
}
