package com.rental.db;

import com.rental.config.AppConfig;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class DBConnection {
    private DBConnection() { }

    public static Connection getConnection() throws SQLException {
        String url = AppConfig.get("DB_URL", "db.url",
                "jdbc:mysql://127.0.0.1:3306/car_rental_db?sslMode=REQUIRED&connectionTimeZone=Asia/Kolkata");
        var p = new Properties();
        p.setProperty("user", AppConfig.get("DB_USER", "db.user", "car_rental"));
        p.setProperty("password", AppConfig.get("DB_PASSWORD", "db.password", ""));
        p.setProperty("connectTimeout", "5000");
        p.setProperty("socketTimeout", "15000");
        p.setProperty("characterEncoding", "UTF-8");
        return DriverManager.getConnection(url, p);
    }

}
