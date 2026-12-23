package ca.budgetbucket;

import java.math.BigInteger;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class HistoryTest {
    private final Ledger.Bucket food = new Ledger.Bucket(1, "Groceries", Ledger.ESSENTIAL);
    private final Ledger.Bucket dining = new Ledger.Bucket(2, "Restaurants", Ledger.OPTIONAL);
    private final Ledger.Bucket arts = new Ledger.Bucket(3, "Culture", Ledger.OPTIONAL);

    @Test public void validationRejectsPartialDuplicateAndOverflow() {
        Portion a = new Portion(food, 7000);
        Portion b = new Portion(dining, 3000);
        Portion.validate(List.of(a, b), 10000);
        assertThrows(IllegalArgumentException.class, () -> Portion.validate(List.of(a, b), 9999));
        assertThrows(IllegalArgumentException.class, () -> Portion.validate(List.of(a, b), 10001));
        assertThrows(IllegalArgumentException.class, () -> Portion.validate(List.of(a, a), 14000));
        assertThrows(IllegalArgumentException.class, () -> Portion.validate(
                List.of(a, new Portion(dining, Long.MAX_VALUE)), Long.MAX_VALUE));
    }

    @Test public void activityCountsOnceAndMatchesEitherPortion() {
        food.add(new Ledger.Expense(42, 7000, 0, "", "Market"));
        arts.add(new Ledger.Expense(42, 3000, 0, "", "Market"));
        var buckets = List.of(food, dining, arts);
        History history = new History(buckets);
        assertEquals(1, history.items.size());
        History.Item item = history.items.get(0);
        assertEquals(10000, item.expense().cents());
        assertTrue(item.matches("MARK", 1, item.month()));
        assertTrue(item.matches("", 3, null));
        assertFalse(item.matches("", 2, null));
        assertFalse(item.matches("", 0, item.month().plusMonths(1)));
        MonthView view = new MonthView(buckets, YearMonth.of(1970, 1), Ledger.OPTIONAL, ZoneOffset.UTC);
        assertEquals(BigInteger.valueOf(10000), view.overall);
        assertEquals(BigInteger.valueOf(3000), view.spent);
        assertEquals("Culture", view.buckets.get(0).name);
        assertEquals(BigInteger.ZERO, view.buckets.get(1).total);
    }
}
