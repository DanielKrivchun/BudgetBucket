package ca.budgetbucket;

import static org.junit.Assert.*;
import java.time.*;
import java.util.Arrays;
import java.math.BigInteger;
import org.junit.Test;

public class MonthViewTest {
    @Test public void ranksByLocalMonthAndSectionAcrossNewYear() {
        ZoneId zone = ZoneId.of("America/Edmonton");
        YearMonth jan = YearMonth.of(2027, 1);
        long midnight = jan.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        Ledger.Bucket a = new Ledger.Bucket(1, "Restaurants", Ledger.OPTIONAL);
        Ledger.Bucket b = new Ledger.Bucket(2, "Culture", Ledger.OPTIONAL);
        Ledger.Bucket c = new Ledger.Bucket(3, "Groceries", Ledger.ESSENTIAL);
        a.add(new Ledger.Expense(12500, midnight - 1, ""));
        b.add(new Ledger.Expense(7500, midnight - 1, ""));
        a.add(new Ledger.Expense(50, midnight, ""));
        b.add(new Ledger.Expense(51, midnight, ""));
        c.add(new Ledger.Expense(100, midnight, ""));
        var all = Arrays.asList(a, b, c);
        var december = new MonthView(all, jan.minusMonths(1), Ledger.OPTIONAL, zone);
        var january = new MonthView(all, jan, Ledger.OPTIONAL, zone);
        assertEquals("Restaurants", december.buckets.get(0).name);
        assertEquals(BigInteger.valueOf(20000), december.spent);
        assertEquals("Culture", january.buckets.get(0).name);
        assertEquals(BigInteger.valueOf(101), january.spent);
        assertEquals(BigInteger.valueOf(201), january.overall);
        assertEquals(BigInteger.ZERO, new MonthView(all, jan.plusMonths(1), Ledger.OPTIONAL, zone).spent);
    }
}
