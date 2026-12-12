package com.rental.dao;

import com.rental.db.DBConnection;
import com.rental.model.Payment;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class PaymentDAO {
    void paid(Connection con, int rentalId, BigDecimal amount, Payment.Method method) throws SQLException {
        if (amount == null || amount.signum() <= 0 || method == null)
            throw new IllegalArgumentException("A positive amount and payment method are required.");
        try (var st = con.prepareStatement("INSERT INTO payments(rental_id,amount,payment_method,payment_status) VALUES(?,?,?,'PAID')")) {
            st.setInt(1, rentalId); st.setBigDecimal(2, amount); st.setString(3, method.name()); st.executeUpdate();
        }
    }

    void refund(Connection con, int rentalId) throws SQLException {
        try (var st = con.prepareStatement("UPDATE payments SET payment_status='REFUNDED' WHERE rental_id=? AND payment_status IN ('PAID','PENDING')")) {
            st.setInt(1, rentalId); st.executeUpdate();
        }
    }

    public List<Payment> forRental(int rentalId) throws SQLException {
        var rows = new ArrayList<Payment>();
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement("SELECT * FROM payments WHERE rental_id=? ORDER BY payment_id")) {
            st.setInt(1, rentalId);
            try (var rs = st.executeQuery()) {
                while (rs.next()) rows.add(new Payment(rs.getInt("payment_id"), rentalId, rs.getBigDecimal("amount"),
                        Payment.Method.valueOf(rs.getString("payment_method")), rs.getTimestamp("payment_date").toLocalDateTime(),
                        Payment.Status.valueOf(rs.getString("payment_status"))));
            }
        }
        return rows;
    }
}
