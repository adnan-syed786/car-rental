package com.rental.console;

import java.sql.SQLException;

public final class ConsoleErrors {
    private ConsoleErrors() { }

    public static void attempt(Action task) {
        try {
            task.run();
        } catch (SQLException e) {
            error(e);
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    public static void error(SQLException e) {
        if (e.getErrorCode() == 1062) {
            System.out.println("Duplicate entry: registration, phone, email and license must be unique.");
        } else if (e.getErrorCode() == 1451) {
            System.out.println("Cannot delete a car with rental history. Set MAINTENANCE to retain its records.");
        } else if (e.getErrorCode() == 1452) {
            System.out.println("Car, customer or rental not found. Check the selected IDs.");
        } else if (e.getErrorCode() == 1213 || e.getErrorCode() == 1205) {
            System.out.println("Another transaction is using this record. Please retry.");
        } else if (e.getSQLState() != null && e.getSQLState().startsWith("08")) {
            System.out.println("Cannot connect to MySQL. Check server, URL and credentials.");
        } else if (e.getErrorCode() == 1045) {
            System.out.println("MySQL login denied. Check DB_USER / DB_PASSWORD.");
        } else {
            System.out.println("Database operation failed (SQL state " + e.getSQLState() + ", code " + e.getErrorCode() + "). Check setup and server logs.");
        }
    }

    @FunctionalInterface
    public interface Action { void run() throws SQLException; }
}
