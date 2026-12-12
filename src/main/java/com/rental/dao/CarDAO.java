package com.rental.dao;

import com.rental.db.DBConnection;
import com.rental.model.Car;
import java.math.BigDecimal;
import java.sql.*;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class CarDAO {
    public int add(Car car) throws SQLException {
        if (car.regNo() == null || !car.regNo().matches("[A-Z0-9-]{6,20}"))
            throw new IllegalArgumentException("Registration must contain 6-20 uppercase letters, digits or hyphens.");
        if (car.brand() == null || car.brand().isBlank() || car.brand().length() > 50
                || car.model() == null || car.model().isBlank() || car.model().length() > 60)
            throw new IllegalArgumentException("Enter a valid brand and model.");
        checkPrice(car.price());
        if (car.seats() < 1 || car.seats() > 20 || car.year() < 1900 || car.year() > Year.now().getValue() + 1)
            throw new IllegalArgumentException("Invalid seats or manufacture year.");
        if (car.category() == null || car.fuel() == null || car.transmission() == null || car.status() == null
                || car.status() == Car.Status.RENTED)
            throw new IllegalArgumentException("New cars must be AVAILABLE or MAINTENANCE.");
        String sql = "INSERT INTO cars(reg_no,brand,model,category,fuel_type,transmission,seats,year,price_per_day,status) VALUES(?,?,?,?,?,?,?,?,?,?)";
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, car.regNo()); st.setString(2, car.brand()); st.setString(3, car.model());
            st.setString(4, car.category().name()); st.setString(5, car.fuel().name());
            st.setString(6, car.transmission().name()); st.setInt(7, car.seats()); st.setInt(8, car.year());
            st.setBigDecimal(9, car.price()); st.setString(10, car.status().name());
            st.executeUpdate();
            try (var rs = st.getGeneratedKeys()) {
                if (!rs.next()) throw new SQLException("No car ID returned.");
                return rs.getInt(1);
            }
        }
    }

    public List<Car> all() throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement("SELECT * FROM cars ORDER BY car_id"); var rs = st.executeQuery()) {
            return list(rs);
        }
    }

    public List<Car> available(Car.Category category, Car.Fuel fuel, Car.Transmission gear, BigDecimal max) throws SQLException {
        if (max != null) checkPrice(max);
        StringBuilder sql = new StringBuilder("SELECT * FROM cars WHERE status='AVAILABLE'");
        var args = new ArrayList<Object>();
        if (category != null) { sql.append(" AND category=?"); args.add(category.name()); }
        if (fuel != null) { sql.append(" AND fuel_type=?"); args.add(fuel.name()); }
        if (gear != null) { sql.append(" AND transmission=?"); args.add(gear.name()); }
        if (max != null) { sql.append(" AND price_per_day<=?"); args.add(max); }
        sql.append(" ORDER BY price_per_day, car_id");
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) st.setObject(i + 1, args.get(i));
            try (var rs = st.executeQuery()) { return list(rs); }
        }
    }

    public Optional<Car> find(int id) throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement("SELECT * FROM cars WHERE car_id=?")) {
            st.setInt(1, id);
            try (var rs = st.executeQuery()) { return rs.next() ? Optional.of(read(rs)) : Optional.empty(); }
        }
    }

    public void updatePrice(int id, BigDecimal price) throws SQLException {
        checkPrice(price);
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement("UPDATE cars SET price_per_day=? WHERE car_id=?")) {
            st.setBigDecimal(1, price); st.setInt(2, id);
            if (st.executeUpdate() == 0) throw new IllegalArgumentException("Car not found.");
        }
    }

    public void updateStatus(int id, Car.Status status) throws SQLException {
        if (status == null || status == Car.Status.RENTED)
            throw new IllegalArgumentException("Use the rental workflow to rent a car.");
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(
                "UPDATE cars SET status=? WHERE car_id=? AND status<>'RENTED' AND NOT EXISTS (SELECT 1 FROM rentals WHERE car_id=? AND status='ACTIVE')")) {
            st.setString(1, status.name()); st.setInt(2, id); st.setInt(3, id);
            if (st.executeUpdate() == 0) throw new IllegalArgumentException("Car not found or currently rented.");
        }
    }

    public void delete(int id) throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(
                "DELETE FROM cars WHERE car_id=? AND status<>'RENTED' AND NOT EXISTS (SELECT 1 FROM rentals WHERE car_id=? AND status='ACTIVE')")) {
            st.setInt(1, id); st.setInt(2, id);
            if (st.executeUpdate() == 0) throw new IllegalArgumentException("Car not found or currently rented.");
        }
    }

    public static void checkPrice(BigDecimal price) {
        if (price == null || price.signum() <= 0 || price.scale() > 2 || price.compareTo(new BigDecimal("9999999.99")) > 0)
            throw new IllegalArgumentException("Amount must be 0.01 to 9,999,999.99, with at most two decimals.");
    }

    private List<Car> list(ResultSet rs) throws SQLException {
        var cars = new ArrayList<Car>();
        while (rs.next()) cars.add(read(rs));
        return cars;
    }

    private Car read(ResultSet rs) throws SQLException {
        return new Car(rs.getInt("car_id"), rs.getString("reg_no"), rs.getString("brand"), rs.getString("model"),
                Car.Category.valueOf(rs.getString("category")), Car.Fuel.valueOf(rs.getString("fuel_type")),
                Car.Transmission.valueOf(rs.getString("transmission")), rs.getInt("seats"), rs.getInt("year"),
                rs.getBigDecimal("price_per_day"), Car.Status.valueOf(rs.getString("status")));
    }
}
