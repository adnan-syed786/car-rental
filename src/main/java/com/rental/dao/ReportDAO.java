package com.rental.dao;

import com.rental.db.DBConnection;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class ReportDAO {
    public record Table(List<String> columns, List<List<String>> rows) { }

    public BigDecimal revenue() throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(
                "SELECT COALESCE(SUM(amount),0) FROM payments WHERE payment_status='PAID'"); var rs = st.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    public Table active(boolean overdue) throws SQLException {
        String sql = "SELECT r.rental_id AS ID,c.reg_no AS Registration,CONCAT(c.brand,' ',c.model) AS Car,"
                + "u.name AS Customer,u.phone AS Phone,r.rent_date AS Start,r.expected_return_date AS Due,"
                + "GREATEST(DATEDIFF(?,r.expected_return_date),0) AS Late_days "
                + "FROM rentals r JOIN cars c ON r.car_id=c.car_id JOIN customers u ON r.customer_id=u.customer_id "
                + "WHERE r.status='ACTIVE'" + (overdue ? " AND r.expected_return_date<?" : "")
                + " ORDER BY r.expected_return_date,r.rental_id";
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(sql)) {
            st.setObject(1, RentalDAO.today());
            if (overdue) st.setObject(2, RentalDAO.today());
            try (var rs = st.executeQuery()) { return table(rs); }
        }
    }

    public Table popularCategories() throws SQLException {
        String sql = "SELECT c.category AS Category,COUNT(r.rental_id) AS Bookings "
                + "FROM cars c LEFT JOIN rentals r ON r.car_id=c.car_id AND r.status<>'CANCELLED' "
                + "GROUP BY c.category ORDER BY Bookings DESC,c.category";
        return query(sql);
    }

    public Table topCars() throws SQLException {
        String sql = "SELECT c.car_id AS ID,c.reg_no AS Registration,CONCAT(c.brand,' ',c.model) AS Car,"
                + "COALESCE(SUM(p.amount),0) AS Revenue_INR FROM cars c "
                + "LEFT JOIN rentals r ON r.car_id=c.car_id "
                + "LEFT JOIN payments p ON p.rental_id=r.rental_id AND p.payment_status='PAID' "
                + "GROUP BY c.car_id,c.reg_no,c.brand,c.model ORDER BY Revenue_INR DESC,c.car_id";
        return query(sql);
    }

    private Table query(String sql) throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(sql); var rs = st.executeQuery()) {
            return table(rs);
        }
    }

    private Table table(ResultSet rs) throws SQLException {
        var cols = new ArrayList<String>();
        var rows = new ArrayList<List<String>>();
        int n = rs.getMetaData().getColumnCount();
        for (int i = 1; i <= n; i++) cols.add(rs.getMetaData().getColumnLabel(i));
        while (rs.next()) {
            var row = new ArrayList<String>();
            for (int i = 1; i <= n; i++) row.add(rs.getString(i) == null ? "-" : rs.getString(i));
            rows.add(row);
        }
        return new Table(cols, rows);
    }
}
