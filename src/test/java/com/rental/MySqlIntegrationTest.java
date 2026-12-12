package com.rental;

import com.rental.dao.*;
import com.rental.db.DBConnection;
import com.rental.model.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.math.BigDecimal;
import java.sql.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RENTAL_MYSQL_TEST", matches = "true")
class MySqlIntegrationTest extends MySqlTestBase {
    private final CarDAO cars = new CarDAO();
    private final RentalDAO rentals = new RentalDAO();
    private final PaymentDAO payments = new PaymentDAO();

    @Test void seededReportsAndFiltersWork() throws Exception {
        assertEquals(12, cars.all().size());
        assertEquals(9, cars.available(null, null, null, null).size());
        assertEquals(1, cars.available(Car.Category.SUV, Car.Fuel.ELECTRIC, Car.Transmission.AUTOMATIC, new BigDecimal("4500")).size());
        var reports = new ReportDAO();
        assertEquals(new BigDecimal("59400.00"), reports.revenue());
        assertEquals(2, reports.active(false).rows().size());
        assertEquals(1, reports.active(true).rows().size());
        assertEquals(4, reports.popularCategories().rows().size());
        assertEquals("24000.00", reports.topCars().rows().getFirst().getLast());
    }

    @Test void bookingCommitsCarRentalAndPayment() throws Exception {
        Rental r = book(2);
        assertEquals(new BigDecimal("6600.00"), r.baseCost());
        assertEquals(Car.Status.RENTED, cars.find(2).orElseThrow().status());
        assertEquals(Payment.Status.PAID, payments.forRental(r.id()).getFirst().status());
        assertEquals(new BigDecimal("6600.00"), payments.forRental(r.id()).getFirst().amount());
        assertEquals(Rental.Status.ACTIVE, rentals.find(r.id()).orElseThrow().status());
    }

    @Test void bookingRollsBackIfPaymentInsertFails() throws Exception {
        failPayment("INSERT");
        assertThrows(SQLException.class, () -> book(2));
        assertEquals(Car.Status.AVAILABLE, cars.find(2).orElseThrow().status());
        assertEquals(4, count("rentals"));
        assertEquals(5, count("payments"));
    }

    @Test void concurrentBookingsHaveExactlyOneWinner() throws Exception {
        assertEquals(1, race(() -> book(2)));
        assertEquals(5, count("rentals"));
        assertEquals(6, count("payments"));
    }

    @Test void overdueReturnKeepsOriginalRateAfterPriceChange() throws Exception {
        cars.updatePrice(6, new BigDecimal("9999.99"));
        Rental r = rentals.returnCar(2, 2, RentalDAO.today(), Payment.Method.UPI);
        assertEquals(new BigDecimal("16500.00"), r.lateFee());
        assertEquals(new BigDecimal("33000.00"), r.totalCost());
        assertEquals(Rental.Status.RETURNED, r.status());
        assertEquals(Car.Status.AVAILABLE, cars.find(6).orElseThrow().status());
        assertEquals(2, payments.forRental(2).size());
        assertThrows(IllegalArgumentException.class, () -> rentals.returnCar(2, 2, RentalDAO.today(), Payment.Method.CASH));
    }

    @Test void onTimeReturnAddsNoExtraPayment() throws Exception {
        Rental r = rentals.returnCar(1, 1, RentalDAO.today(), null);
        assertEquals(new BigDecimal("0.00"), r.lateFee());
        assertEquals(1, payments.forRental(1).size());
    }

    @Test void returnRollsBackIfExtraPaymentFails() throws Exception {
        failPayment("INSERT");
        assertThrows(SQLException.class, () -> rentals.returnCar(2, 2, RentalDAO.today(), Payment.Method.CASH));
        assertEquals(Rental.Status.ACTIVE, rentals.find(2).orElseThrow().status());
        assertEquals(Car.Status.RENTED, cars.find(6).orElseThrow().status());
        assertEquals(1, payments.forRental(2).size());
    }

    @Test void concurrentReturnsChargeLateFeeOnce() throws Exception {
        assertEquals(1, race(() -> rentals.returnCar(2, 2, RentalDAO.today(), Payment.Method.CARD)));
        assertEquals(2, payments.forRental(2).size());
    }

    @Test void cancellationRefundsAndRejectsRepeatedActions() throws Exception {
        rentals.cancel(1, 1);
        assertEquals(Rental.Status.CANCELLED, rentals.find(1).orElseThrow().status());
        assertEquals(Car.Status.AVAILABLE, cars.find(1).orElseThrow().status());
        assertEquals(Payment.Status.REFUNDED, payments.forRental(1).getFirst().status());
        assertEquals(new BigDecimal("54000.00"), new ReportDAO().revenue());
        assertThrows(IllegalArgumentException.class, () -> rentals.cancel(1, 1));
        assertThrows(IllegalArgumentException.class, () -> rentals.returnCar(1, 1, RentalDAO.today(), null));
    }

    @Test void cancellationRollsBackIfRefundFails() throws Exception {
        failPayment("UPDATE");
        assertThrows(SQLException.class, () -> rentals.cancel(1, 1));
        assertEquals(Rental.Status.ACTIVE, rentals.find(1).orElseThrow().status());
        assertEquals(Car.Status.RENTED, cars.find(1).orElseThrow().status());
        assertEquals(Payment.Status.PAID, payments.forRental(1).getFirst().status());
    }

    @Test void ownershipAndInvalidDatesDoNotChangeRecords() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> rentals.cancel(1, 2));
        assertThrows(IllegalArgumentException.class, () -> rentals.returnCar(1, 2, RentalDAO.today(), null));
        assertThrows(IllegalArgumentException.class, () -> rentals.returnCar(1, 1, RentalDAO.today().plusDays(1), null));
        assertThrows(IllegalArgumentException.class, () -> rentals.returnCar(1, 1, RentalDAO.today().minusDays(3), null));
        assertThrows(IllegalArgumentException.class, () -> rentals.book(2, 1, RentalDAO.today().minusDays(1), RentalDAO.today(), Payment.Method.CASH));
        assertThrows(SQLException.class, () -> rentals.book(2, Integer.MAX_VALUE, RentalDAO.today(), RentalDAO.today().plusDays(1), Payment.Method.CASH));
        assertEquals(Car.Status.AVAILABLE, cars.find(2).orElseThrow().status());
        assertEquals(Rental.Status.ACTIVE, rentals.find(1).orElseThrow().status());
    }

    @Test void fleetRulesPreserveRentalHistory() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> cars.delete(1));
        assertThrows(IllegalArgumentException.class, () -> cars.updateStatus(1, Car.Status.AVAILABLE));
        assertThrows(SQLException.class, () -> cars.delete(3));
        cars.updateStatus(2, Car.Status.MAINTENANCE);
        assertThrows(IllegalArgumentException.class, () -> book(2));
        cars.updateStatus(2, Car.Status.AVAILABLE);
        cars.delete(2);
        assertTrue(cars.find(2).isEmpty());
    }

    @Test void uniqueConstraintsAndCustomerLookupWork() throws Exception {
        var dao = new CustomerDAO();
        assertEquals(1, dao.byPhone("9876500001").orElseThrow().id());
        assertEquals(1, dao.byLicense("MH0120210012345").orElseThrow().id());
        assertEquals(1, rentals.history(1).size());
        assertThrows(SQLException.class, () -> dao.add(new Customer(0, "Test", "9876500001", "new@example.com", "TESTLICENSE", "Pune")));
        assertThrows(SQLException.class, () -> dao.add(new Customer(0, "Test", "9876500010", "new@example.com", "MH0120210012345", "Pune")));
        assertThrows(SQLException.class, () -> dao.add(new Customer(0, "Test", "9876500010", "aarav@example.com", "TESTLICENSE", "Pune")));
        assertThrows(SQLException.class, () -> cars.add(new Car(0, "MH02AB1234", "Tata", "Tiago", Car.Category.HATCHBACK,
                Car.Fuel.PETROL, Car.Transmission.MANUAL, 5, 2025, new BigDecimal("1500"), Car.Status.AVAILABLE)));
    }

    private Rental book(int carId) throws SQLException {
        return rentals.book(carId, 1, RentalDAO.today(), RentalDAO.today().plusDays(3), Payment.Method.CASH);
    }

    private void failPayment(String event) throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement(
                "CREATE TRIGGER fail_payment BEFORE " + event + " ON payments FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Injected payment failure'")) {
            st.execute();
        }
    }

    private int count(String table) throws SQLException {
        try (var con = DBConnection.getConnection(); var st = con.prepareStatement("SELECT COUNT(*) FROM " + table); var rs = st.executeQuery()) {
            rs.next(); return rs.getInt(1);
        }
    }

    private int race(Task task) throws Exception {
        var ready = new CountDownLatch(2);
        var go = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> job = () -> {
                ready.countDown();
                if (!go.await(10, TimeUnit.SECONDS)) throw new TimeoutException();
                try { task.run(); return true; }
                catch (IllegalArgumentException e) { return false; }
            };
            var a = pool.submit(job); var b = pool.submit(job);
            assertTrue(ready.await(10, TimeUnit.SECONDS)); go.countDown();
            return (a.get(20, TimeUnit.SECONDS) ? 1 : 0) + (b.get(20, TimeUnit.SECONDS) ? 1 : 0);
        }
    }

    @FunctionalInterface private interface Task { Object run() throws SQLException; }
}
