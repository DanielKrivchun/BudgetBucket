package ca.budgetbucket;

import java.math.BigInteger;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class IncomeTest {
    @Test public void fixedGoalReservesCapacityButDoesNotReduceProjectedSavings() {
        MonthlyPlan initial = new MonthlyPlan(500000, Collections.emptyMap(), SavingsGoal.fixed(50000), null);
        MonthlyPlan plan = initial.withTarget(1, 450000);
        assertEquals(0, plan.unallocated());
        assertEquals(50000, plan.projectedSavings());
        assertThrows(IllegalArgumentException.class, () -> plan.withTarget(2, 100));
    }

    @Test public void percentReservesFromProjectionRoundedToNearestCent() {
        SavingsGoal goal = SavingsGoal.percent(1000);
        MonthlyPlan plan = new MonthlyPlan(500000, Collections.emptyMap(), goal, 420000L).withTarget(1, 450000);
        assertEquals(0, plan.unallocated());
        assertEquals(50000, plan.projectedSavings());
        assertThrows(IllegalArgumentException.class, () -> plan.withTarget(2, 100));
        assertEquals(1, goal.reserve(5));
        assertEquals(Long.MAX_VALUE, SavingsGoal.percent(10000).reserve(Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> SavingsGoal.percent(10001));
    }

    @Test public void confirmationChangesSurplusAndShowsOverlappingGapsNotTheirSum() {
        MonthlyPlan estimate = new MonthlyPlan(500000, Collections.singletonMap(1L, 450000L),
                SavingsGoal.fixed(50000), null);
        BigInteger spent = BigInteger.valueOf(400000);
        assertEquals(BigInteger.valueOf(100000), estimate.surplus(spent));
        MonthlyPlan confirmed = estimate.withIncome(500000, estimate.goal(), 420000L);
        assertEquals(estimate.targets(), confirmed.targets());
        assertEquals(50000, confirmed.projectedSavings());
        assertEquals(BigInteger.valueOf(20000), confirmed.surplus(spent));
        assertEquals(BigInteger.valueOf(30000), confirmed.spendingGap());
        assertEquals(BigInteger.valueOf(80000), confirmed.gapIncludingGoal());
        assertEquals(BigInteger.valueOf(-400000), estimate.withIncome(0, estimate.goal(), 0L).surplus(spent));
    }

    @Test public void aLargeCorrectionCannotWrapIntoNewSpendingCapacity() {
        MonthlyPlan plan = new MonthlyPlan(0, Collections.singletonMap(1L, Long.MAX_VALUE),
                SavingsGoal.fixed(100), null);
        assertThrows(IllegalArgumentException.class, () -> plan.withTarget(2, 100));
    }

    @Test public void movingMoneyDoesNotDiscardConfirmedIncomeOrSavings() {
        MonthlyPlan plan = new MonthlyPlan(500000, Collections.emptyMap(), SavingsGoal.fixed(50000), 420000L)
                .withTarget(1, 430000).withTarget(2, 20000);
        MonthlyPlan moved = plan.transfer(new Ledger.Bucket(1, "Rent", Ledger.ESSENTIAL), 2, 1000);
        assertEquals(plan.actual(), moved.actual());
        assertEquals(plan.goal(), moved.goal());
        assertEquals(BigInteger.valueOf(80000), moved.gapIncludingGoal());
    }
}
