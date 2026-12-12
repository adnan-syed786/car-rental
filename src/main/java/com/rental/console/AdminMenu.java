package com.rental.console;

import com.rental.model.Customer;
import com.rental.security.AdminAuth;
import static com.rental.console.ConsoleErrors.attempt;

public final class AdminMenu {
    private final Input input;
    private final FleetMenu fleet;
    private final CustomerMenu customers;
    private final RentalMenu rentals;
    private final ReportMenu reports;

    public AdminMenu(Input input, FleetMenu fleet, CustomerMenu customers, RentalMenu rentals, ReportMenu reports) {
        this.input = input;
        this.fleet = fleet;
        this.customers = customers;
        this.rentals = rentals;
        this.reports = reports;
    }

    public void show() {
        if (!AdminAuth.enabled()) {
            System.out.println("Admin disabled. Set ADMIN_PASSWORD or admin.password in db.properties.");
            return;
        }
        if (!AdminAuth.matches(input.password("Admin password: "))) {
            System.out.println("Incorrect password.");
            return;
        }
        while (true) {
            System.out.println("\nADMIN\n1 Fleet management (view cars / add new car)\n2 Search cars\n3 Register customer"
                    + "\n4 Find customer / history\n5 Rent a car\n6 Return a car\n7 Cancel active booking"
                    + "\n8 Reports\n9 Show all customers\n0 Back");
            int choice = input.number("Choose: ", 0, 9);
            if (choice == 0) return;
            attempt(() -> {
                switch (choice) {
                    case 1 -> fleet.show();
                    case 2 -> fleet.search();
                    case 3 -> customers.register();
                    case 4 -> {
                        Customer c = customers.findCustomer();
                        if (c != null) rentals.history(c.id());
                    }
                    case 5 -> {
                        Customer c = customers.selectCustomer();
                        if (c != null) rentals.book(c.id());
                    }
                    case 6 -> rentals.returnCar(null);
                    case 7 -> rentals.cancel(null);
                    case 8 -> reports.show();
                    case 9 -> customers.showAll();
                    default -> throw new IllegalArgumentException("Invalid menu choice.");
                }
            });
        }
    }
}
