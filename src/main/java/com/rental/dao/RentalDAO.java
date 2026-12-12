package com.rental.dao;

import com.rental.db.DBConnection;
import com.rental.model.Payment;
import com.rental.model.Rental;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.rental.model.Car;
import com.rental.model.Customer;

public final class RentalDAO {
    private final PaymentDAO payments = new PaymentDAO();

    public static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Kolkata"));
    }

    public static BigDecimal baseCost(BigDecimal rate, LocalDate start, LocalDate end) {
        CarDAO.checkPrice(rate);
        if (start == null || end == null || !end.isAfter(start))
            throw new IllegalArgumentException("Expected return must be after the rental date (minimum one day).");
        BigDecimal cost = rate.multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(start, end))).setScale(2);
        checkTotal(cost);
        return cost;
    }

    public static BigDecimal lateFee(Rental r, LocalDate actual) {
        if (actual == null || actual.isBefore(r.rentDate()))
            throw new IllegalArgumentException("Actual return cannot precede the rental date.");
        long days = Math.max(0, ChronoUnit.DAYS.between(r.expectedReturnDate(), actual));
        long booked = ChronoUnit.DAYS.between(r.rentDate(), r.expectedReturnDate());
        return r.baseCost().multiply(BigDecimal.valueOf(days)).multiply(new BigDecimal("1.50"))
                .divide(BigDecimal.valueOf(booked), 2, RoundingMode.HALF_UP);
    }

    public Rental book(int carId, int customerId, LocalDate start, LocalDate end, Payment.Method method) throws SQLException {
        if (start == null || start.isBefore(today()))
            throw new IllegalArgumentException("New bookings cannot start in the past.");
        if (method == null) throw new IllegalArgumentException("Select a payment method.");
        try (var con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                BigDecimal rate;
                try (var st = con.prepareStatement("SELECT price_per_day,status FROM cars WHERE car_id=? FOR UPDATE")) {
                    st.setInt(1, carId);
                    try (var rs = st.executeQuery()) {
                        if (!rs.next()) throw new IllegalArgumentException("Car not found.");
                        if (!rs.getString("status").equals("AVAILABLE"))
                            throw new IllegalArgumentException("Car is no longer available.");
                        rate = rs.getBigDecimal("price_per_day");
                    }
                }
                try (var st = con.prepareStatement("SELECT rental_id FROM rentals WHERE car_id=? AND status='ACTIVE' FOR UPDATE")) {
                    st.setInt(1, carId);
                    try (var rs = st.executeQuery()) {
                        if (rs.next()) throw new IllegalArgumentException("Car already has an active booking.");
                    }
                }
                BigDecimal cost = baseCost(rate, start, end);
                int id;
                try (var st = con.prepareStatement("INSERT INTO rentals(car_id,customer_id,rent_date,expected_return_date,base_cost,total_cost,status) VALUES(?,?,?,?,?,?,'ACTIVE')", Statement.RETURN_GENERATED_KEYS)) {
                    st.setInt(1, carId); st.setInt(2, customerId); st.setObject(3, start); st.setObject(4, end);
                    st.setBigDecimal(5, cost); st.setBigDecimal(6, cost); st.executeUpdate();
                    try (var rs = st.getGeneratedKeys()) {
                        if (!rs.next()) throw new SQLException("No rental ID returned.");
                        id = rs.getInt(1);
                    }
                }
                setCar(con, carId, "RENTED");
                payments.paid(con, id, cost, method);
                con.commit();
                return new Rental(id, carId, customerId, start, end, null, cost, BigDecimal.ZERO.setScale(2), cost, Rental.Status.ACTIVE);
            } catch (SQLException | RuntimeException e) {
                rollback(con, e);
                throw e;
            }
        }
    }

    public Rental returnCar(int id, Integer ownerId, LocalDate actual, Payment.Method method) throws SQLException {
        if (actual == null || actual.isAfter(today()))
            throw new IllegalArgumentException("Actual return must be today or an earlier date.");
        try (var con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                Rental r = lockActive(con, id, ownerId);
                BigDecimal fee = lateFee(r, actual);
                BigDecimal total = r.baseCost().add(fee);
                checkTotal(total);
                if (fee.signum() > 0 && method == null)
                    throw new IllegalArgumentException("A payment method is required for the late fee.");
                try (var st = con.prepareStatement("UPDATE rentals SET actual_return_date=?,late_fee=?,total_cost=?,status='RETURNED' WHERE rental_id=?")) {
                    st.setObject(1, actual); st.setBigDecimal(2, fee); st.setBigDecimal(3, total); st.setInt(4, id); st.executeUpdate();
                }
                setCar(con, r.carId(), "AVAILABLE");
                if (fee.signum() > 0) payments.paid(con, id, fee, method);
                con.commit();
                return new Rental(id, r.carId(), r.customerId(), r.rentDate(), r.expectedReturnDate(), actual,
                        r.baseCost(), fee, total, Rental.Status.RETURNED);
            } catch (SQLException | RuntimeException e) {
                rollback(con, e);
                throw e;
            }
        }
    }

    public void cancel(int id, Integer ownerId) throws SQLException {
        try (var con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                Rental r = lockActive(con, id, ownerId);
                try (var st = con.prepareStatement("UPDATE rentals SET status='CANCELLED' WHERE rental_id=?")) {
                    st.setInt(1, id); st.executeUpdate();
                }
                setCar(con, r.carId(), "AVAILABLE");
                payments.refund(con, id);
                con.commit();
            } catch (SQLException | RuntimeException e) {
                rollback(con, e);
                throw e;
            }
        }
    }

    public Optional<Rental> find(int id) throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement("SELECT * FROM rentals WHERE rental_id=?")) {
            st.setInt(1, id);
            try (var rs = st.executeQuery()) { return rs.next() ? Optional.of(read(rs)) : Optional.empty(); }
        }
    }

    public List<Rental> history(int customerId) throws SQLException {
        var rows = new ArrayList<Rental>();
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement("SELECT * FROM rentals WHERE customer_id=? ORDER BY rent_date DESC,rental_id DESC")) {
            st.setInt(1, customerId);
            try (var rs = st.executeQuery()) { while (rs.next()) rows.add(read(rs)); }
        }
        return rows;
    }

    public List<Rental> activeForCustomer(int customerId) throws SQLException {
        var rows = new ArrayList<Rental>();
        String sql = "SELECT * FROM rentals WHERE customer_id=? AND status='ACTIVE' ORDER BY expected_return_date,rental_id";
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(sql)) {
            st.setInt(1, customerId);
            try (var rs = st.executeQuery()) { while (rs.next()) rows.add(read(rs)); }
        }
        return rows;
    }

    public record Details(Car car, Customer customer) { }

    public Details details(int rentalId) throws SQLException {
        String sql = "SELECT c.*,u.customer_id AS owner_id,u.name AS owner_name,u.phone,u.email,u.license_no,u.city "
                + "FROM rentals r JOIN cars c ON c.car_id=r.car_id JOIN customers u ON u.customer_id=r.customer_id "
                + "WHERE r.rental_id=?";
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(sql)) {
            st.setInt(1, rentalId);
            try (var rs = st.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Rental not found.");
                var car = new Car(rs.getInt("car_id"), rs.getString("reg_no"), rs.getString("brand"), rs.getString("model"),
                        Car.Category.valueOf(rs.getString("category")), Car.Fuel.valueOf(rs.getString("fuel_type")),
                        Car.Transmission.valueOf(rs.getString("transmission")), rs.getInt("seats"), rs.getInt("year"),
                        rs.getBigDecimal("price_per_day"), Car.Status.valueOf(rs.getString("status")));
                var customer = new Customer(rs.getInt("owner_id"), rs.getString("owner_name"), rs.getString("phone"),
                        rs.getString("email"), rs.getString("license_no"), rs.getString("city"));
                return new Details(car, customer);
            }
        }
    }

    private Rental lockActive(Connection con, int id, Integer ownerId) throws SQLException {
        int carId;
        try (var st = con.prepareStatement("SELECT car_id FROM rentals WHERE rental_id=?")) {
            st.setInt(1, id);
            try (var rs = st.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Rental not found.");
                carId = rs.getInt(1);
            }
        }
        try (var st = con.prepareStatement("SELECT car_id FROM cars WHERE car_id=? FOR UPDATE")) {
            st.setInt(1, carId);
            try (var rs = st.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Car not found.");
            }
        }
        try (var st = con.prepareStatement("SELECT * FROM rentals WHERE rental_id=? FOR UPDATE")) {
            st.setInt(1, id);
            try (var rs = st.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Rental not found.");
                Rental r = read(rs);
                if (ownerId != null && r.customerId() != ownerId)
                    throw new IllegalArgumentException("This rental belongs to another customer.");
                if (r.status() != Rental.Status.ACTIVE)
                    throw new IllegalArgumentException("Only an ACTIVE rental can be returned or cancelled.");
                return r;
            }
        }
    }

    private void setCar(Connection con, int id, String status) throws SQLException {
        try (var st = con.prepareStatement("UPDATE cars SET status=? WHERE car_id=?")) {
            st.setString(1, status); st.setInt(2, id); st.executeUpdate();
        }
    }

    private static void checkTotal(BigDecimal total) {
        if (total.compareTo(new BigDecimal("9999999999.99")) > 0)
            throw new IllegalArgumentException("Rental total exceeds the supported amount.");
    }

    private void rollback(Connection con, Exception e) {
        try { con.rollback(); } catch (SQLException ex) { e.addSuppressed(ex); }
    }

    private Rental read(ResultSet rs) throws SQLException {
        return new Rental(rs.getInt("rental_id"), rs.getInt("car_id"), rs.getInt("customer_id"),
                rs.getObject("rent_date", LocalDate.class), rs.getObject("expected_return_date", LocalDate.class),
                rs.getObject("actual_return_date", LocalDate.class), rs.getBigDecimal("base_cost"),
                rs.getBigDecimal("late_fee"), rs.getBigDecimal("total_cost"), Rental.Status.valueOf(rs.getString("status")));
    }
}
