package com.rental.console;

import com.rental.dao.CarDAO;
import com.rental.model.Car;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Year;
import java.util.Locale;
import static com.rental.console.ConsoleErrors.attempt;
import static com.rental.console.TablePrinter.carTable;

public final class FleetMenu {
    private final Input input;
    private final CarDAO cars = new CarDAO();

    public FleetMenu(Input input) { this.input = input; }

    public void show() throws SQLException {
        while (true) {
            System.out.println("\nFLEET\n1 View all cars\n2 Add car\n3 Update daily price\n4 Set AVAILABLE / MAINTENANCE\n5 Delete car\n0 Back");
            int choice = input.number("Choose: ", 0, 5);
            if (choice == 0) {
                return;
            }
            attempt(() -> {
                switch (choice) {
                    case 1 ->
                        carTable(cars.all());
                    case 2 -> {
                        String reg = input.text("Registration (no spaces): ", 20).toUpperCase(Locale.ROOT);
                        String brand = input.text("Brand: ", 50);
                        String model = input.text("Model: ", 60);
                        var category = input.pick("Category", Car.Category.class, false);
                        var fuel = input.pick("Fuel", Car.Fuel.class, false);
                        var gear = input.pick("Transmission", Car.Transmission.class, false);
                        int seats = input.number("Seats: ", 1, 20);
                        int year = input.number("Manufacture year: ", 1900, Year.now().getValue() + 1);
                        BigDecimal rate = input.money("Daily price (INR): ", false);
                        int id = cars.add(new Car(0, reg, brand, model, category, fuel, gear, seats, year, rate, Car.Status.AVAILABLE));
                        System.out.println("Car added. ID: " + id);
                    }
                    case 3 -> {
                        cars.updatePrice(input.id("Car ID: "), input.money("New daily price: ", false));
                        System.out.println("Daily price updated. Existing bookings retain their booked rate.");
                    }
                    case 4 -> {
                        int id = input.id("Car ID: ");
                        System.out.println("1 AVAILABLE   2 MAINTENANCE");
                        var status = input.number("Choose: ", 1, 2) == 1 ? Car.Status.AVAILABLE : Car.Status.MAINTENANCE;
                        cars.updateStatus(id, status);
                        System.out.println("Status updated.");
                    }
                    case 5 -> {
                        cars.delete(input.id("Car ID: "));
                        System.out.println("Car deleted.");
                    }
                    default ->
                        throw new IllegalArgumentException("Invalid menu choice.");
                }
            });
        }
    }

    public void search() throws SQLException {
        while (true) {
            var category = input.pick("Category", Car.Category.class, true);
            var fuel = input.pick("Fuel", Car.Fuel.class, true);
            var gear = input.pick("Transmission", Car.Transmission.class, true);
            carTable(cars.available(category, fuel, gear, null));
            System.out.println("\n1 Search again   0 Back to main menu");
            if (input.number("Choose: ", 0, 1) == 0) return;
        }
    }
}
