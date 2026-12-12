package com.rental.model;

import java.math.BigDecimal;

public record Car(int id, String regNo, String brand, String model, Category category,
                  Fuel fuel, Transmission transmission, int seats, int year,
                  BigDecimal price, Status status) {
    public enum Category { HATCHBACK, SEDAN, SUV, LUXURY }
    public enum Fuel { PETROL, DIESEL, ELECTRIC, HYBRID }
    public enum Transmission { MANUAL, AUTOMATIC }
    public enum Status { AVAILABLE, RENTED, MAINTENANCE }
}
