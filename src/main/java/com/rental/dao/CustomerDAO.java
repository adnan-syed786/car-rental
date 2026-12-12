package com.rental.dao;

import com.rental.db.DBConnection;
import com.rental.model.Customer;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class CustomerDAO {
    public int add(Customer c) throws SQLException {
        if (c.name() == null || c.name().isBlank() || c.name().length() > 100
                || c.city() == null || c.city().isBlank() || c.city().length() > 80)
            throw new IllegalArgumentException("Enter a valid name and city.");
        if (c.phone() == null || !c.phone().matches("\\+?[0-9]{10,15}"))
            throw new IllegalArgumentException("Phone must contain 10-15 digits, optionally prefixed with +.");
        if (c.email() == null || c.email().length() > 120 || !c.email().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new IllegalArgumentException("Enter a valid email address.");
        if (c.licenseNo() == null || !c.licenseNo().matches("[A-Z0-9-]{6,30}"))
            throw new IllegalArgumentException("License must contain 6-30 uppercase letters, digits or hyphens.");
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(
                "INSERT INTO customers(name,phone,email,license_no,city) VALUES(?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, c.name()); st.setString(2, c.phone()); st.setString(3, c.email());
            st.setString(4, c.licenseNo()); st.setString(5, c.city()); st.executeUpdate();
            try (var rs = st.getGeneratedKeys()) {
                if (!rs.next()) throw new SQLException("No customer ID returned.");
                return rs.getInt(1);
            }
        }
    }

    public Optional<Customer> find(int id) throws SQLException {
        return query("SELECT * FROM customers WHERE customer_id=?", id);
    }

    public Optional<Customer> byPhone(String phone) throws SQLException {
        return query("SELECT * FROM customers WHERE phone=?", phone);
    }

    public Optional<Customer> byLicense(String license) throws SQLException {
        return query("SELECT * FROM customers WHERE license_no=?", license);
    }

    public List<Customer> all() throws SQLException {
        var rows = new ArrayList<Customer>();
        try (var con = DBConnection.getConnection();
             var st = con.prepareStatement("SELECT * FROM customers ORDER BY customer_id");
             var rs = st.executeQuery()) {
            while (rs.next()) {
                rows.add(new Customer(rs.getInt("customer_id"), rs.getString("name"),
                        rs.getString("phone"), rs.getString("email"),
                        rs.getString("license_no"), rs.getString("city")));
            }
        }
        return rows;
    }

    private Optional<Customer> query(String sql, Object val) throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(sql)) {
            st.setObject(1, val);
            try (var rs = st.executeQuery()) {
                return rs.next() ? Optional.of(new Customer(rs.getInt("customer_id"), rs.getString("name"),
                        rs.getString("phone"), rs.getString("email"), rs.getString("license_no"), rs.getString("city"))) : Optional.empty();
            }
        }
    }
}
