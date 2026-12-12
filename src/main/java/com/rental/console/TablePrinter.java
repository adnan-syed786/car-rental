package com.rental.console;

import com.rental.model.Car;
import java.util.ArrayList;
import java.util.List;

public final class TablePrinter {
    private TablePrinter() { }

    public static void carTable(List<Car> list) {
        var rows = new ArrayList<List<String>>();
        for (Car c : list) {
            rows.add(List.of("" + c.id(), c.regNo(), c.brand() + " " + c.model(), c.category().name(),
                    c.fuel().name(), c.transmission().name(), "" + c.seats(), "" + c.year(), c.price().toPlainString(), c.status().name()));
        }
        table(List.of("ID", "Registration", "Car", "Category", "Fuel", "Gear", "Seats", "Year", "INR/day", "Status"), rows);
    }

    public static void table(List<String> cols, List<List<String>> rows) {
        if (rows.isEmpty()) {
            System.out.println("No records found.");
            return;
        }
        int[] widths = new int[cols.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = clean(cols.get(i)).length();
            for (var row : rows) {
                widths[i] = Math.max(widths[i], clean(row.get(i)).length());
            }
            widths[i] = Math.min(widths[i], 35);
        }
        printRow(cols, widths);
        for (int width : widths) {
            System.out.print("-".repeat(width + 3));
        }
        System.out.println();
        for (var row : rows) {
            printRow(row, widths);
        }
        System.out.println(rows.size() + " record(s).");
    }

    private static String clean(String s) {
        return s.replaceAll("[\\p{Cntrl}]", " ");
    }

    private static void printRow(List<String> row, int[] widths) {
        for (int i = 0; i < widths.length; i++) {
            String s = clean(row.get(i));
            if (s.length() > widths[i]) {
                s = s.substring(0, widths[i] - 1) + "~";
            }
            System.out.printf("%-" + widths[i] + "s | ", s);
        }
        System.out.println();
    }
}
