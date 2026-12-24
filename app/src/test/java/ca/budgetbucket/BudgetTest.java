package ca.budgetbucket;

import java.math.BigInteger;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class BudgetTest {
    private final YearMonth month = YearMonth.of(2026, 12);
    private final long date = month.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    private final Ledger.Bucket food = new Ledger.Bucket(1, "Restaurants", Ledger.OPTIONAL, 50000L, month);
    private final Ledger.Bucket culture = new Ledger.Bucket(2, "Culture", Ledger.OPTIONAL, 30000L, month);
    private final Ledger.Bucket rent = new Ledger.Bucket(3, "Rent", Ledger.ESSENTIAL, 10000L, month);
    private final List<Ledger.Bucket> buckets = Arrays.asList(food, culture, rent);

    private MonthView view() {
        return new MonthView(buckets, month, Ledger.OPTIONAL, ZoneOffset.UTC);
    }

    @Test public void initialPlanRequiresExplicitTargetsAndFitsIncomeExactly() {
        assertEquals(0, Money.allocation("0.00"));
        assertThrows(IllegalArgumentException.class, () -> Money.allocation(""));
        assertThrows(IllegalArgumentException.class, () -> Money.allocation("-1"));
        assertThrows(IllegalArgumentException.class, () -> MonthView.unallocated(90000,
                Arrays.asList(new Ledger.Bucket(4, "Missing", Ledger.OPTIONAL))));
        assertEquals(BigInteger.ZERO, MonthView.unallocated(90000, buckets));
        assertEquals(BigInteger.valueOf(-1), MonthView.unallocated(89999, buckets));
        assertEquals(BigInteger.valueOf(10000), MonthView.unallocated(100000, buckets));
        assertEquals(BigInteger.valueOf(80000), view().remaining());
        assertEquals(BigInteger.valueOf(90000), view().totalBudget);
    }

    @Test public void overspendingCountsInSectionAndOverallEvenBeyondIncome() {
        food.add(new Ledger.Expense(12500, date, ""));
        culture.add(new Ledger.Expense(7500, date, ""));
        MonthView initial = view();
        assertEquals(BigInteger.valueOf(60000), initial.remaining());
        assertEquals(BigInteger.valueOf(37500), initial.buckets.get(0).remaining());
        assertEquals(BigInteger.valueOf(22500), initial.buckets.get(1).remaining());
        food.add(new Ledger.Expense(40000, date, ""));
        assertEquals(BigInteger.valueOf(-2500), view().buckets.get(0).remaining());
        assertEquals(BigInteger.valueOf(20000), view().remaining());
        rent.add(new Ledger.Expense(40000, date, ""));
        assertEquals(BigInteger.valueOf(-10000), view().overallRemaining());
        assertEquals(BigInteger.valueOf(20000), view().remaining());
        assertEquals(BigInteger.ZERO, new MonthView(buckets, month.minusMonths(1),
                Ledger.OPTIONAL, ZoneOffset.UTC).totalBudget);
        assertEquals(BigInteger.valueOf(90000), new MonthView(buckets, month.plusMonths(1),
                Ledger.OPTIONAL, ZoneOffset.UTC).overallRemaining());
    }
}
