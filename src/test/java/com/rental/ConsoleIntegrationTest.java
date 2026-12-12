package com.rental;

import com.rental.dao.CarDAO;
import com.rental.dao.CustomerDAO;
import com.rental.dao.PaymentDAO;
import com.rental.dao.RentalDAO;
import com.rental.model.Car;
import com.rental.model.Payment;
import com.rental.model.Rental;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RENTAL_MYSQL_TEST", matches = "true")
class ConsoleIntegrationTest extends MySqlTestBase {
    private static final String PASSWORD = "console-test-password";

    @Test void adminFleetValidationSearchAndAllReports() throws Exception {
        String out = console("wrong", "1", "incorrect", "1", PASSWORD,
                "1", "2", "MH99ZZ9999", "Tata", "Tiago", "1", "1", "1", "0", "5", "2500", "2025", "bad", "-10", "1800",
                "1", "3", "13", "2000", "4", "13", "2", "4", "13", "1", "5", "13", "0",
                "2", "0", "0", "0", "0.01",
                "4", "1", "9000000000",
                "8", "1", "2", "3", "4", "5", "0", "0", "0");
        contains(out, "Incorrect password.", "Enter a whole number", "Car added. ID: 13", "Daily price updated.",
                "Status updated.", "Car deleted.", "No records found.", "Customer not found.",
                "59400.00", "Revenue_INR", "Late_days", "Bookings", "Goodbye.");
        assertTrue(new CarDAO().find(13).isEmpty());
    }

    @Test void customerRegistrationBookingReturnCancellationAndHistory() throws Exception {
        String today = com.rental.console.Input.formatDate(RentalDAO.today());
        String due = com.rental.console.Input.formatDate(RentalDAO.today().plusDays(3));
        String out = console("2", "2", "Console Customer", "9876500099", "console@example.com", "CONSOLELICENSE99", "Pune",
                "2", "2", today, due, "2", "3", "5",
                "5", "1", "4", "5", today,
                "5", "5", "2", "3", today, due, "3", "5", "6", "3", "6",
                "0", "2", "1", "9876500099", "WRONGLICENSE", "0");
        contains(out, "Customer registered. ID: 6", "Welcome, Console Customer", "Booking saved.",
                "BOOKING DETAILS", "Console Customer", "Hyundai i20", "2200.00", "Booked days: 3",
                "Your active rentals:", "Enter the rental ID shown above:",
                "This rental belongs to another customer.", "Return saved successfully.",
                "Booking saved.", "Booking cancelled.", "REFUNDED", "Phone and license do not match");
        var rentals = new RentalDAO();
        assertEquals(Rental.Status.RETURNED, rentals.find(5).orElseThrow().status());
        assertEquals(Rental.Status.CANCELLED, rentals.find(6).orElseThrow().status());
        assertEquals(Car.Status.AVAILABLE, new CarDAO().find(2).orElseThrow().status());
        assertEquals(Car.Status.AVAILABLE, new CarDAO().find(3).orElseThrow().status());
        assertEquals(Payment.Status.REFUNDED, new PaymentDAO().forRental(6).getFirst().status());
        assertEquals(2, rentals.history(new CustomerDAO().byPhone("9876500099").orElseThrow().id()).size());
    }

    @Test void overdueReturnValidatesDatesAndCollectsLatePayment() throws Exception {
        String out = console("1", PASSWORD,
                "6", "2", RentalDAO.today().plusDays(1).toString(),
                "6", "2", "32-02-2026", "07-12-2026", "3",
                "6", "2", "7", "2", "0", "0", "0");
        contains(out, "Actual return cannot be in the future.", "Enter a real date as dd-MM-yyyy", "Late fee: INR 16500.00",
                "Total: INR 33000.00", "Extra payment: INR 16500.00", "Return saved successfully.");
        assertEquals(new BigDecimal("33000.00"), new RentalDAO().find(2).orElseThrow().totalCost());
        assertEquals(2, new PaymentDAO().forRental(2).size());
    }

    @Test void duplicateRegistrationAndInvalidBookingAreHandled() throws Exception {
        String out = console("1", PASSWORD,
                "3", "Duplicate", "9876500001", "duplicate@example.com", "DUPLICATELICENSE", "Pune",
                "5", "1", "1", "9876500001", "2", "01-01-2000", "02-01-2000", "0", "0");
        contains(out, "Duplicate entry:", "Rent date cannot be in the past.", "Goodbye.");
        assertEquals(Car.Status.AVAILABLE, new CarDAO().find(2).orElseThrow().status());
        assertEquals(1, new RentalDAO().history(1).size());
    }

    private String console(String... lines) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var builder = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), "com.rental.Main");
        builder.redirectErrorStream(true);
        builder.environment().put("ADMIN_PASSWORD", PASSWORD);
        Process proc = builder.start();
        try (var pool = Executors.newSingleThreadExecutor()) {
            var output = pool.submit(() -> new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
            try (var input = proc.getOutputStream()) {
                input.write((String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));
            }
            try {
                assertTrue(proc.waitFor(20, TimeUnit.SECONDS), "Console must exit after scripted input");
                assertEquals(0, proc.exitValue());
                String text = output.get(5, TimeUnit.SECONDS);
                assertFalse(text.contains("Database operation failed"), text);
                assertFalse(text.contains("Exception in thread"), text);
                return text;
            } finally { proc.destroyForcibly(); }
        }
    }

    private void contains(String output, String... values) {
        for (String value : values) assertTrue(output.contains(value), "Missing: " + value + "\n" + output);
    }
}
