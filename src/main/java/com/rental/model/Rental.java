package com.rental.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Rental(int id, int carId, int customerId, LocalDate rentDate,
                     LocalDate expectedReturnDate, LocalDate actualReturnDate,
                     BigDecimal baseCost, BigDecimal lateFee, BigDecimal totalCost, Status status) {
    public enum Status { ACTIVE, RETURNED, CANCELLED }
}
