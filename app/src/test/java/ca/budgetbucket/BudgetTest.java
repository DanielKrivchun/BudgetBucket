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

    @Test public void newBucketCapacityIncludesFutureIncomeCorrectionsButNotResets() {
        Ledger.Settings config = new Ledger.Settings(true, "CAD", 100000L, month, true);
        java.util.Map<YearMonth, MonthlyPlan> overrides = new java.util.HashMap<>();
        MonthlyPlan plan = new MonthlyPlan(100000, MonthlyPlan.ongoingTargets(buckets, month));
        overrides.put(month, plan.withIncome(105000, SavingsGoal.NONE, 99000L));
        overrides.put(month.plusMonths(1), null);
        overrides.put(month.plusMonths(2), plan.withIncome(96000, SavingsGoal.fixed(5000), null));
        assertEquals(1000, MonthlyPlan.availableForNewBucket(config, buckets, overrides, month, Ledger.Scope.ONWARD));
        assertEquals(15000, MonthlyPlan.availableForNewBucket(config, buckets, overrides, month, Ledger.Scope.MONTH));
    }

    @Test public void newBucketsReserveLaterIncreasesEvenIfTheyEndInFebruary() {
        food.schedule.put(month.plusMonths(1), 55000L);
        food.schedule.put(month.plusMonths(2), 40000L);
        Ledger.Settings config = new Ledger.Settings(true, "CAD", 100000L, month, true);
        assertEquals(5000, MonthlyPlan.availableForNewBucket(config, buckets, java.util.Collections.emptyMap(),
                month, Ledger.Scope.ONWARD));
        assertEquals(10000, MonthlyPlan.availableForNewBucket(config, buckets, java.util.Collections.emptyMap(),
                month, Ledger.Scope.MONTH));
    }

    @Test public void editReusesTheBucketsOwnAllocationWithoutSpendingOtherTargets() {
        MonthlyPlan plan = new MonthlyPlan(95000, MonthlyPlan.ongoingTargets(buckets, month));
        assertEquals(0, plan.withTarget(culture.id, 35000).unallocated());
        assertEquals(35000, plan.withTarget(culture.id, 0).unallocated());
        assertThrows(IllegalArgumentException.class, () -> plan.withTarget(culture.id, 35001));
        assertThrows(IllegalArgumentException.class, () -> plan.withTarget(culture.id, -1));
    }

    @Test public void transferCoversOverspendingWithoutMovingThePurchase() {
        culture.add(new Ledger.Expense(32000, date, "Tickets"));
        MonthlyPlan plan = new MonthlyPlan(95000, MonthlyPlan.ongoingTargets(buckets, month));
        MonthlyPlan moved = plan.transfer(view().buckets.get(1), culture.id, 2000);
        MonthView after = new MonthView(buckets, month, Ledger.OPTIONAL, ZoneOffset.UTC, moved.targets());
        assertEquals(BigInteger.ZERO, after.buckets.get(0).remaining());
        assertEquals(BigInteger.valueOf(48000), after.buckets.get(1).remaining());
        assertEquals(BigInteger.valueOf(32000), after.overall);
        assertEquals(BigInteger.valueOf(90000), after.totalBudget);
        assertEquals(5000, moved.unallocated());
    }

    @Test public void transferIsLimitedToPositiveRemainingAndDistinctPlannedBuckets() {
        food.add(new Ledger.Expense(48000, date, ""));
        MonthlyPlan plan = new MonthlyPlan(90000, MonthlyPlan.ongoingTargets(buckets, month));
        Ledger.Bucket source = view().buckets.get(0);
        for (long invalid : new long[]{-1, 0, 2001, Long.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () -> plan.transfer(source, rent.id, invalid));
        assertThrows(IllegalArgumentException.class, () -> plan.transfer(source, source.id, 1));
        assertThrows(IllegalArgumentException.class, () -> plan.transfer(source, 999, 1));
        MonthlyPlan moved = plan.transfer(source, rent.id, 2000);
        assertEquals(BigInteger.valueOf(78000), new MonthView(buckets, month,
                Ledger.OPTIONAL, ZoneOffset.UTC, moved.targets()).budget);
        assertEquals(BigInteger.valueOf(12000), new MonthView(buckets, month,
                Ledger.ESSENTIAL, ZoneOffset.UTC, moved.targets()).budget);
        assertEquals(Long.valueOf(50000), plan.targets().get(food.id));
    }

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
