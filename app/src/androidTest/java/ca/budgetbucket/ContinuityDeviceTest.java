package ca.budgetbucket;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ContinuityDeviceTest {
    private final YearMonth dec = YearMonth.of(2026, 12);
    private final YearMonth nov = dec.minusMonths(1), jan = dec.plusMonths(1);
    private final String database = "continuity-" + UUID.randomUUID() + ".db";
    private long restaurants, shopping;

    private Ledger open() {
        return new Ledger(ApplicationProvider.getApplicationContext(), database, Clock.systemDefaultZone());
    }

    private void startPlan() {
        try (Ledger ledger = open()) {
            ledger.start(Arrays.asList(new Ledger.Bucket(0, "Restaurants", Ledger.OPTIONAL, 30000L, nov),
                    new Ledger.Bucket(0, "Shopping", Ledger.OPTIONAL, 10000L, nov)), 50000L, nov);
            List<Ledger.Bucket> buckets = ledger.readBuckets();
            shopping = buckets.get(0).id;
            restaurants = buckets.get(1).id;
            long time = dec.atDay(12).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            ledger.recordExpense(Collections.singletonList(new Portion(buckets.get(1), 32000)),
                    new Ledger.Expense(32000, time, "Dinner"));
        }
    }

    private MonthlyPlan plan(Ledger ledger, YearMonth month) {
        return ledger.planFor(month);
    }

    private void check(YearMonth month, long dinner, long shop, long spent) {
        try (Ledger ledger = open()) {
            MonthlyPlan plan = plan(ledger, month);
            assertEquals(Long.valueOf(dinner), plan.targets().get(restaurants));
            assertEquals(Long.valueOf(shop), plan.targets().get(shopping));
            MonthView view = new MonthView(ledger.readBuckets(), month, null, ZoneId.systemDefault(), plan.targets());
            assertEquals(spent, view.overall.longValueExact());
            assertEquals(dinner + shop - spent, view.overallRemaining().longValueExact());
        }
    }

    @Test public void newBucketDefaultsOnwardAcrossIncomeCorrectionsAndSkipsResets() {
        startPlan();
        try (Ledger ledger = open()) {
            ledger.updateIncome(dec, 50000, SavingsGoal.NONE, 47000L);
            ledger.updateIncome(jan, 45000, SavingsGoal.fixed(1000), 42000L);
            ledger.resetPlan(jan.plusMonths(1));
            assertThrows(IllegalArgumentException.class,
                    () -> ledger.createBucket("Too much", Ledger.OPTIONAL, 4001L, dec));
            ledger.createBucket("Books", Ledger.OPTIONAL, 4000L, dec);
            ledger.createBucket("Gifts", Ledger.OPTIONAL, 6000L, dec, Ledger.Scope.MONTH);
        }
        try (Ledger ledger = open()) {
            assertEquals(4, ledger.readBuckets().size());
            assertEquals(10000, plan(ledger, nov).unallocated());
            assertEquals(0, plan(ledger, dec).unallocated());
            assertEquals(Long.valueOf(47000), plan(ledger, dec).actual());
            assertEquals(0, plan(ledger, jan).unallocated());
            assertEquals(Long.valueOf(42000), plan(ledger, jan).actual());
            assertEquals(SavingsGoal.fixed(1000), plan(ledger, jan).goal());
            assertNull(plan(ledger, jan.plusMonths(1)));
            assertEquals(6000, plan(ledger, jan.plusMonths(2)).unallocated());
        }
    }

    @Test public void transferBeforeTheOriginalPlanStartsWithTheExplicitMonth() {
        try (Ledger ledger = open()) {
            ledger.start(Arrays.asList(new Ledger.Bucket(0, "Restaurants", Ledger.OPTIONAL, 30000L, jan),
                    new Ledger.Bucket(0, "Shopping", Ledger.OPTIONAL, 10000L, jan)), 50000L, jan);
            for (Ledger.Bucket b : ledger.readBuckets()) {
                if (b.name.equals("Shopping")) shopping = b.id;
                if (b.name.equals("Restaurants")) restaurants = b.id;
            }
            ledger.planMonth(dec, 50000, Arrays.asList(
                    new Ledger.Bucket(restaurants, "Restaurants", Ledger.OPTIONAL, 28000L, dec),
                    new Ledger.Bucket(shopping, "Shopping", Ledger.OPTIONAL, 12000L, dec)));
            ledger.transfer(dec, shopping, restaurants, 2000, Ledger.Scope.ONWARD);
            assertNull(plan(ledger, nov));
        }
        check(dec, 30000, 10000, 0);
        check(jan, 32000, 8000, 0);
    }

    @Test public void futureSpendingLimitsOngoingMovesEvenWithoutATargetChange() {
        startPlan();
        try (Ledger ledger = open()) {
            assertThrows(IllegalArgumentException.class,
                    () -> ledger.transfer(nov, restaurants, shopping, 1, Ledger.Scope.ONWARD));
        }
        check(nov, 30000, 10000, 0);
        check(dec, 30000, 10000, 32000);
        try (Ledger ledger = open()) {
            ledger.assignTarget(dec, restaurants, 33000, Ledger.Scope.MONTH);
            assertThrows(IllegalArgumentException.class,
                    () -> ledger.transfer(nov, restaurants, shopping, 1001, Ledger.Scope.ONWARD));
        }
        check(nov, 30000, 10000, 0);
        check(dec, 33000, 10000, 32000);
        try (Ledger ledger = open()) {
            ledger.resetPlan(dec);
            ledger.transfer(nov, restaurants, shopping, 1001, Ledger.Scope.ONWARD);
            assertNull(plan(ledger, dec));
        }
        check(jan, 28999, 11001, 0);
    }

    @Test public void ongoingTransfersCarryTargetsNotBalancesAcrossNewYear() {
        startPlan();
        try (Ledger ledger = open()) {
            ledger.transfer(dec, shopping, restaurants, 2000, Ledger.Scope.ONWARD);
        }
        check(nov, 30000, 10000, 0);
        check(dec, 32000, 8000, 32000);
        check(jan, 32000, 8000, 0);
    }

    @Test public void temporaryTransferAndTemporaryEditDoNotLeakIntoAnOngoingChange() {
        startPlan();
        try (Ledger ledger = open()) {
            ledger.transfer(dec, shopping, restaurants, 2000);
        }
        check(nov, 30000, 10000, 0);
        check(dec, 32000, 8000, 32000);
        check(jan, 30000, 10000, 0);
        try (Ledger ledger = open()) {
            ledger.assignTarget(dec, shopping, 7000, Ledger.Scope.MONTH);
            ledger.transfer(dec, shopping, restaurants, 1000, Ledger.Scope.ONWARD);
        }
        check(dec, 33000, 6000, 32000);
        check(jan, 31000, 9000, 0);
    }

    @Test public void targetEditsRespectFutureSavingsAndResetsAndRollbackAsAUnit() {
        startPlan();
        try (Ledger ledger = open()) {
            ledger.updateIncome(jan, 50000, SavingsGoal.fixed(5000), 42000L);
            ledger.resetPlan(jan.plusMonths(1));
            assertThrows(IllegalArgumentException.class, () -> ledger.assignTarget(dec, restaurants, 35001));
        }
        check(dec, 30000, 10000, 32000);
        check(jan, 30000, 10000, 0);
        try (Ledger ledger = open()) {
            ledger.assignTarget(dec, restaurants, 35000);
        }
        check(nov, 30000, 10000, 0);
        check(dec, 35000, 10000, 32000);
        check(jan, 35000, 10000, 0);
        try (Ledger ledger = open()) {
            assertEquals(Long.valueOf(42000), plan(ledger, jan).actual());
            assertEquals(0, plan(ledger, jan).unallocated());
            assertNull(plan(ledger, jan.plusMonths(1)));
        }
        check(jan.plusMonths(2), 35000, 10000, 0);
    }
}
