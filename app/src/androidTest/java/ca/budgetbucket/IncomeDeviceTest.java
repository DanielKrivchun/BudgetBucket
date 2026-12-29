package ca.budgetbucket;

import android.content.Context;
import android.content.ContextWrapper;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.time.YearMonth;
import java.util.Collections;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

public class IncomeDeviceTest {
    @Test public void incomeCorrectionsAreMonthlyAndPreserveTargetsAcrossReopen() {
        Context context = new ContextWrapper(ApplicationProvider.getApplicationContext()) {
            final File file = new File(getCacheDir(), UUID.randomUUID() + ".db");
            @Override public File getDatabasePath(String name) { return file; }
        };
        YearMonth month = YearMonth.of(2026, 12);
        try (Ledger ledger = new Ledger(context)) {
            Ledger.Bucket rent = new Ledger.Bucket(0, "Rent", Ledger.ESSENTIAL, 450000L, month);
            ledger.start(Collections.singletonList(rent), 500000L, month, SavingsGoal.percent(1000));
            try {
                ledger.createBucket("Extra", Ledger.OPTIONAL, 100L, month);
                fail("An extra dollar should exceed capacity");
            } catch (IllegalArgumentException expected) {
                assertEquals(1, ledger.readBuckets().size());
            }
            ledger.updateIncome(month, 500000, SavingsGoal.fixed(50000), 420000L);
        }
        try (Ledger ledger = new Ledger(context)) {
            MonthlyPlan plan = resolve(ledger, month);
            assertEquals(Long.valueOf(420000), plan.actual());
            assertEquals(500000, plan.income());
            assertEquals(SavingsGoal.fixed(50000), plan.goal());
            assertEquals(50000, plan.projectedSavings());
            MonthlyPlan next = resolve(ledger, month.plusMonths(1));
            assertNull(next.actual());
            assertEquals(SavingsGoal.percent(1000), next.goal());
            assertEquals(plan.targets(), next.targets());
            ledger.updateIncome(month, 300000, plan.goal(), null);
            assertEquals(-200000, resolve(ledger, month).unallocated());
            ledger.resetPlan(month);
            assertNull(resolve(ledger, month));
            assertEquals(next, resolve(ledger, month.plusMonths(1)));
        }
    }

    private MonthlyPlan resolve(Ledger ledger, YearMonth month) {
        return MonthlyPlan.resolve(ledger.settings(), ledger.readBuckets(), ledger.monthOverrides(), month);
    }
}
