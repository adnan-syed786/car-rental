package com.rental.console;

import com.rental.model.Customer;
import java.sql.SQLException;
import static com.rental.console.ConsoleErrors.attempt;

public final class CustomerSession {
    private final Input input;
    private final FleetMenu fleet;
    private final CustomerMenu customers;
    private final RentalMenu rentals;

    public CustomerSession(Input input, FleetMenu fleet, CustomerMenu customers, RentalMenu rentals) {
        this.input = input;
        this.fleet = fleet;
        this.customers = customers;
        this.rentals = rentals;
    }

    public void show() throws SQLException {
        Customer c = customers.identify();
        if (c == null) return;
        System.out.println("Welcome, " + c.name() + ".");
        while (true) {
            System.out.println("\n1 Search available cars\n2 Rent a car\n3 My rental history / payments"
                    + "\n4 Return a car\n5 Cancel active booking\n0 Sign out");
            int choice = input.number("Choose: ", 0, 5);
            if (choice == 0) return;
            attempt(() -> {
                switch (choice) {
                    case 1 -> fleet.search();
                    case 2 -> rentals.book(c.id());
                    case 3 -> rentals.history(c.id());
                    case 4 -> rentals.returnCar(c.id());
                    case 5 -> rentals.cancel(c.id());
                    default -> throw new IllegalArgumentException("Invalid menu choice.");
                }
            });
        }
    }
}
