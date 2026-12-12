package com.rental.console;

import com.rental.dao.ReportDAO;
import java.sql.SQLException;
import static com.rental.console.TablePrinter.table;

public final class ReportMenu {
    private final Input input;
    private final ReportDAO reports = new ReportDAO();

    public ReportMenu(Input input) { this.input = input; }

    public void show() throws SQLException {
        while (true) {
            System.out.println("\nREPORTS\n1 Revenue collected\n2 Active rentals\n3 Overdue rentals\n4 Popular categories\n5 Top-earning cars\n0 Back");
            int choice = input.number("Choose: ", 0, 5);
            if (choice == 0) {
                return;
            }
            if (choice == 1) {
                System.out.println("Total collected (PAID only): INR " + reports.revenue());
                continue;
            }
            ReportDAO.Table t = switch (choice) {
                case 2 ->
                    reports.active(false);
                case 3 ->
                    reports.active(true);
                case 4 ->
                    reports.popularCategories();
                case 5 ->
                    reports.topCars();
                default ->
                    throw new IllegalArgumentException("Invalid menu choice.");
            };
            table(t.columns(), t.rows());
        }
    }
}
