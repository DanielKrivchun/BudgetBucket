package ca.budgetbucket;

import org.junit.Test;
import java.time.LocalDate;

import static org.junit.Assert.assertEquals;

public class FrequencyTest {
    @Test public void monthlyBillsReturnToTheOriginalDayAfterAShortMonth() {
        LocalDate start = LocalDate.of(2028, 1, 31);
        assertEquals(start, Frequency.MONTHLY.date(start, 0));
        assertEquals(LocalDate.of(2028, 2, 29), Frequency.MONTHLY.date(start, 1));
        assertEquals(LocalDate.of(2028, 3, 31), Frequency.MONTHLY.date(start, 2));
    }

    @Test public void weeklyBillsCrossCalendarYears() {
        assertEquals(LocalDate.of(2029, 1, 8), Frequency.WEEKLY.date(LocalDate.of(2028, 12, 25), 2));
    }
}
