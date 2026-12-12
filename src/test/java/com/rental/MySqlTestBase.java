package com.rental;

import com.rental.db.DBConnection;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

abstract class MySqlTestBase {
    private static String name;

    private static Connection server() throws SQLException {
        return DriverManager.getConnection(System.getenv("TEST_SERVER_URL"), System.getenv("DB_USER"), System.getenv("DB_PASSWORD"));
    }

    @BeforeAll static void create() throws Exception {
        name = System.getenv("TEST_DB_NAME");
        if (name == null || !name.matches("car_rental_test_[a-f0-9]{32}"))
            throw new IllegalArgumentException("Tests require a new disposable database name.");
        if (!System.getenv("DB_URL").contains("/" + name + "?"))
            throw new IllegalArgumentException("Test URL mismatch.");
        try (var con = server(); var st = con.prepareStatement("CREATE DATABASE `" + name + "`")) {
            st.execute();
        }
    }

    @BeforeEach void seed() throws Exception {
        try (var con = DBConnection.getConnection()) {
            for (String table : new String[]{"payments", "rentals", "customers", "cars"}) {
                try (var st = con.prepareStatement("DROP TABLE IF EXISTS " + table)) { st.execute(); }
            }
            String schema = Files.readString(Path.of("schema.sql")).replace("car_rental_db", name);
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) try (var st = con.prepareStatement(sql)) { st.execute(); }
            }
        }
    }

    @AfterAll static void drop() throws Exception {
        if (name != null && name.matches("car_rental_test_[a-f0-9]{32}")) {
            try (var con = server(); var st = con.prepareStatement("DROP DATABASE `" + name + "`")) {
                st.execute();
            }
        }
    }
}
