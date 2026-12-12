package com.rental.console;

import com.rental.dao.CarDAO;
import com.rental.dao.RentalDAO;
import com.rental.dao.PaymentDAO;
import com.rental.dao.CustomerDAO;
import com.rental.model.Car;
import com.rental.model.Payment;
import com.rental.model.Rental;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import static com.rental.console.TablePrinter.carTable;
import static com.rental.console.TablePrinter.table;

public final class RentalMenu {
    private final Input input;
    private final CarDAO cars = new CarDAO();
    private final RentalDAO rentals = new RentalDAO();
    private final PaymentDAO payments = new PaymentDAO();
    private final CustomerDAO customers = new CustomerDAO();

    public RentalMenu(Input input) { this.input = input; }

    public void book(int customerId) throws SQLException {
        carTable(cars.available(null, null, null, null));
        int id = input.id("Car ID: ");
        Car car = cars.find(id).orElseThrow(() -> new IllegalArgumentException("Car not found."));
        if (car.status() != Car.Status.AVAILABLE) {
            throw new IllegalArgumentException("Car is not available.");
        }
        LocalDate start = input.date("Rent date: ");
        LocalDate end = input.date("Expected return date: ");
        BigDecimal quote = RentalDAO.baseCost(car.price(), start, end);
        if (start.isBefore(RentalDAO.today())) {
            throw new IllegalArgumentException("Rent date cannot be in the past.");
        }
        System.out.println("Base cost: INR " + quote + ". Full base payment is recorded at booking.");
        System.out.println("A booking reserves this car immediately, including future-dated bookings.");
        var method = input.pick("Payment method", Payment.Method.class, false);
        Rental r = rentals.book(id, customerId, start, end, method);
        var customer = customers.find(customerId).orElseThrow(() -> new IllegalArgumentException("Customer not found."));
        showRental(r, car, customer);
        System.out.println("Booking saved. Payment: " + method + " | Paid: INR " + r.baseCost() + " | Status: " + r.status());
    }

    private Rental ownedRental(Integer ownerId) throws SQLException {
        int id;
        if (ownerId != null) {
            var active = rentals.activeForCustomer(ownerId);
            if (active.isEmpty()) {
                System.out.println("You have no active rentals to return or cancel.");
                return null;
            }
            showRentals(active);
            id = input.id("Enter the rental ID shown above: ");
            if (active.stream().noneMatch(r -> r.id() == id))
                throw new IllegalArgumentException("Select an active rental from your list.");
        } else {
            id = input.id("Rental ID: ");
        }
        Rental r = rentals.find(id).orElseThrow(() -> new IllegalArgumentException("Rental not found."));
        if (ownerId != null && r.customerId() != ownerId) {
            throw new IllegalArgumentException("This rental belongs to another customer.");
        }
        if (r.status() != Rental.Status.ACTIVE) {
            throw new IllegalArgumentException("Rental is not ACTIVE.");
        }
        return r;
    }

    public void returnCar(Integer ownerId) throws SQLException {
        Rental r = ownedRental(ownerId);
        if (r == null) return;
        LocalDate actual = input.date("Actual return date: ");
        if (actual.isAfter(RentalDAO.today())) {
            throw new IllegalArgumentException("Actual return cannot be in the future.");
        }
        BigDecimal fee = RentalDAO.lateFee(r, actual);
        BigDecimal rate = r.baseCost().divide(
                BigDecimal.valueOf(ChronoUnit.DAYS.between(r.rentDate(), r.expectedReturnDate())),
                2, java.math.RoundingMode.HALF_UP);
        BigDecimal total = r.baseCost().add(fee);
        System.out.println("Booked days: " + ChronoUnit.DAYS.between(r.rentDate(), r.expectedReturnDate())
                + " | Booked rate: INR " + rate + "/day");
        System.out.println("Already collected at booking (base payment): INR " + r.baseCost());
        System.out.println("Late fee due now: INR " + fee);
        System.out.println("Total rental charge after return: INR " + total);
        var method = fee.signum() > 0 ? input.pick("Pay late fee of INR " + fee + " by", Payment.Method.class, false) : null;
        Rental result = rentals.returnCar(r.id(), ownerId, actual, method);
        var details = rentals.details(result.id());
        showRental(result, details.car(), details.customer());
        System.out.println("\nRETURN PAYMENT SUMMARY");
        System.out.println("Base payment previously collected: INR " + result.baseCost());
        System.out.println("Late-fee payment collected now: INR " + result.lateFee()
                + (result.lateFee().signum() > 0 ? " by " + method : " (none due)"));
        System.out.println("Total rental charge: INR " + result.totalCost());
        System.out.println("Outstanding balance: INR 0.00");
        System.out.println("Return date: " + Input.formatDate(result.actualReturnDate()));
        System.out.println("Rental status: " + result.status() + " | Car status: " + details.car().status());
        System.out.println("Return completed successfully.");
    }

    public void cancel(Integer ownerId) throws SQLException {
        Rental r = ownedRental(ownerId);
        if (r == null) return;
        rentals.cancel(r.id(), ownerId);
        System.out.println("Booking cancelled. Car available; recorded payments marked REFUNDED.");
    }

    public void history(int customerId) throws SQLException {
        var rows = new ArrayList<List<String>>();
        var history = rentals.history(customerId);
        for (Rental r : history) {
            var details = rentals.details(r.id());
            rows.add(List.of("" + r.id(), details.car().brand() + " " + details.car().model(), details.customer().name(),
                    Input.formatDate(r.rentDate()), Input.formatDate(r.expectedReturnDate()), Input.formatDate(r.actualReturnDate()),
                    r.baseCost().toPlainString(), r.lateFee().toPlainString(), r.totalCost().toPlainString(), r.status().name()));
        }
        table(List.of("Rental", "Car", "Customer", "Start", "Due", "Returned", "Base INR", "Late INR", "Total INR", "Status"), rows);
        if (history.isEmpty()) {
            return;
        }
        int id = input.number("Rental ID for payment history (0 to go back): ", 0, Integer.MAX_VALUE);
        if (id == 0) {
            return;
        }
        if (history.stream().noneMatch(r -> r.id() == id)) {
            throw new IllegalArgumentException("Choose a rental in this history.");
        }
        var payRows = new ArrayList<List<String>>();
        for (Payment p : payments.forRental(id)) {
            payRows.add(List.of("" + p.id(), p.amount().toPlainString(),
                    p.method().name(), p.date().toString(), p.status().name()));
        }
        table(List.of("Payment", "Amount INR", "Method", "Date", "Status"), payRows);
    }

    private void showRentals(List<Rental> active) throws SQLException {
        var rows = new ArrayList<List<String>>();
        for (Rental r : active) {
            var details = rentals.details(r.id());
            long days = ChronoUnit.DAYS.between(r.rentDate(), r.expectedReturnDate());
            BigDecimal rate = r.baseCost().divide(BigDecimal.valueOf(days), 2, java.math.RoundingMode.HALF_UP);
            rows.add(List.of("" + r.id(), details.car().regNo(), details.car().brand() + " " + details.car().model(),
                    Input.formatDate(r.rentDate()), Input.formatDate(r.expectedReturnDate()), "" + days,
                    rate.toPlainString(), r.baseCost().toPlainString(), r.status().name()));
        }
        System.out.println("Your active rentals:");
        table(List.of("Rental ID", "Registration", "Car", "Start", "Due", "Days", "INR/day", "Total INR", "Status"), rows);
    }

    private void showRental(Rental rental, Car car, com.rental.model.Customer customer) {
        long days = ChronoUnit.DAYS.between(rental.rentDate(), rental.expectedReturnDate());
        BigDecimal rate = rental.baseCost().divide(BigDecimal.valueOf(days), 2, java.math.RoundingMode.HALF_UP);
        System.out.println("\nBOOKING DETAILS");
        table(List.of("Rental ID", "Customer", "Phone", "Car", "Registration", "Start", "Expected return", "Days", "INR/day", "Base INR", "Status"),
                List.of(List.of("" + rental.id(), customer.name(), customer.phone(), car.brand() + " " + car.model(), car.regNo(),
                        Input.formatDate(rental.rentDate()), Input.formatDate(rental.expectedReturnDate()), "" + days,
                        rate.toPlainString(), rental.baseCost().toPlainString(), rental.status().name())));
    }
}
