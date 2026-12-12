package com.rental.console;

import com.rental.dao.CustomerDAO;
import com.rental.model.Customer;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import static com.rental.console.TablePrinter.table;

public final class CustomerMenu {
    private final Input input;
    private final CustomerDAO customers = new CustomerDAO();

    public CustomerMenu(Input input) { this.input = input; }

    public Customer register() throws SQLException {
        String name = input.text("Full name: ", 100);
        String phone = input.text("Phone (10-15 digits, optional +): ", 16);
        String email = input.text("Email: ", 120).toLowerCase(Locale.ROOT);
        String license = input.text("License number (no spaces): ", 30).toUpperCase(Locale.ROOT);
        String city = input.text("City: ", 80);
        var c = new Customer(0, name, phone, email, license, city);
        int id = customers.add(c);
        System.out.println("Customer registered. ID: " + id);
        return new Customer(id, name, phone, email, license, city);
    }

    public Customer findCustomer() throws SQLException {
        System.out.println("1 Search by phone   2 Search by license");
        Customer c = input.number("Choose: ", 1, 2) == 1
                ? customers.byPhone(input.text("Phone: ", 16)).orElse(null)
                : customers.byLicense(input.text("License: ", 30).toUpperCase(Locale.ROOT)).orElse(null);
        if (c == null) {
            System.out.println("Customer not found.");
        } else {
            table(List.of("ID", "Name", "Phone", "Email", "License", "City"),
                    List.of(List.of("" + c.id(), c.name(), c.phone(), c.email(), c.licenseNo(), c.city())));
        }
        return c;
    }

    public void showAll() throws SQLException {
        var rows = customers.all().stream()
                .map(c -> List.of("" + c.id(), c.name(), c.phone(), c.email(), c.licenseNo(), c.city()))
                .toList();
        table(List.of("ID", "Name", "Phone", "Email", "License", "City"), rows);
    }

    public Customer selectCustomer() throws SQLException {
        System.out.println("1 Find existing customer   2 Register new customer");
        return input.number("Choose: ", 1, 2) == 1 ? findCustomer() : register();
    }

    public Customer identify() throws SQLException {
        System.out.println("\nCUSTOMER\n1 Existing customer   2 Register   0 Back");
        int choice = input.number("Choose: ", 0, 2);
        if (choice == 0) return null;
        if (choice == 2) return register();
        String phone = input.text("Phone: ", 16);
        String license = input.text("License number: ", 30).toUpperCase(Locale.ROOT);
        Customer c = customers.byPhone(phone).filter(x -> x.licenseNo().equalsIgnoreCase(license)).orElse(null);
        if (c == null) System.out.println("Phone and license do not match a customer.");
        return c;
    }

    public Customer identifyById(int id) throws SQLException {
        return customers.find(id).orElseThrow(() -> new IllegalArgumentException("Customer not found after booking."));
    }
}
