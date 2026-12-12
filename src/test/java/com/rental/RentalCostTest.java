package com.rental;

import com.rental.dao.RentalDAO;
import com.rental.model.Rental;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class RentalCostTest {
    private final LocalDate start = LocalDate.of(2026, 12, 1);

    private Rental rental() {
        return new Rental(1, 1, 1, start, start.plusDays(3), null,
                new BigDecimal("300.03"), BigDecimal.ZERO, new BigDecimal("300.03"), Rental.Status.ACTIVE);
    }

    @Test void billsDateDifferenceWithMinimumOneDay() {
        assertEquals(new BigDecimal("300.03"), RentalDAO.baseCost(new BigDecimal("100.01"), start, start.plusDays(3)));
        assertThrows(IllegalArgumentException.class, () -> RentalDAO.baseCost(BigDecimal.TEN, start, start));
        assertThrows(IllegalArgumentException.class, () -> RentalDAO.baseCost(BigDecimal.TEN, start, start.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> RentalDAO.baseCost(new BigDecimal("1.001"), start, start.plusDays(1)));
    }

    @Test void lateFeeUsesBookedRateAndRoundsHalfUp() {
        assertEquals(new BigDecimal("150.02"), RentalDAO.lateFee(rental(), start.plusDays(4)));
        assertEquals(new BigDecimal("300.03"), RentalDAO.lateFee(rental(), start.plusDays(5)));
        assertEquals(new BigDecimal("0.00"), RentalDAO.lateFee(rental(), start.plusDays(3)));
        assertEquals(new BigDecimal("0.00"), RentalDAO.lateFee(rental(), start));
        assertThrows(IllegalArgumentException.class, () -> RentalDAO.lateFee(rental(), start.minusDays(1)));
    }

    @Test void displayDateUsesDayMonthYear() {
        assertEquals("07-12-2026", com.rental.console.Input.formatDate(LocalDate.of(2026, 12, 7)));
        assertEquals("-", com.rental.console.Input.formatDate(null));
    }
}
