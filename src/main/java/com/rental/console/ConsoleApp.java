package com.rental.console;

import java.sql.SQLException;

import static com.rental.console.ConsoleErrors.attempt;
import static com.rental.console.ConsoleErrors.error;
import com.rental.db.DBConnection;

public final class ConsoleApp {
    private final Input input = new Input();
    private final FleetMenu fleet = new FleetMenu(input);
    private final CustomerMenu customers = new CustomerMenu(input);
    private final RentalMenu rentals = new RentalMenu(input);
    private final ReportMenu reports = new ReportMenu(input);
    private final AdminMenu admin = new AdminMenu(input, fleet, customers, rentals, reports);
    private final CustomerSession customer = new CustomerSession(input, fleet, customers, rentals);

    public void run() {
        System.out.println("\nCAR RENTAL MANAGEMENT | INR | | Today: "
                + Input.formatDate(java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))));
        if (!connected()) return;
        while (true) {
            System.out.println("\n1 Admin mode   2 Customer mode   3 Browse available cars   0 Exit");
            switch (input.number("Choose: ", 0, 3)) {
                case 0 -> { System.out.println("Goodbye."); return; }
                case 1 -> attempt(admin::show);
                case 2 -> attempt(customer::show);
                case 3 -> attempt(fleet::search);
            }
        }
    }

    private boolean connected() {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement("SELECT 1"); var rs = st.executeQuery()) {
            return rs.next();
        } catch (SQLException e) {
            error(e);
            System.out.println("Check MySQL and db.properties (see README), then restart.");
            return false;
        }
    }
}
