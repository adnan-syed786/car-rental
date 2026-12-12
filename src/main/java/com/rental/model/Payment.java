package com.rental.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Payment(int id, int rentalId, BigDecimal amount, Method method,
                      LocalDateTime date, Status status) {
    public enum Method { CASH, UPI, CARD }
    public enum Status { PAID, PENDING, REFUNDED }
}
