package ca.budgetbucket;

import static org.junit.Assert.*;
import java.math.BigInteger;
import org.junit.Test;

public class MoneyTest {
    @Test public void parsesMinorUnits() {
        assertEquals(1850, Money.cents("18.50"));
        assertEquals(1850, Money.cents("18,5"));
        assertEquals(1800, Money.cents("18"));
        assertEquals(1, Money.cents(".01"));
        assertEquals(Long.MAX_VALUE, Money.cents("92233720368547758.07"));
    }

    @Test public void rejectsInvalidAmountsWithoutRounding() {
        for (String input : new String[]{"", " ", "0", "0.00", "-1", "1.234", "1,000.00",
                "1e2", "NaN", "92233720368547758.08"}) {
            assertThrows(input, IllegalArgumentException.class, () -> Money.cents(input));
        }
    }

    @Test public void formatsTotalsBeyondLongRange() {
        assertEquals("$92,233,720,368,547,758.08",
                Money.format(BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE)));
    }
}
