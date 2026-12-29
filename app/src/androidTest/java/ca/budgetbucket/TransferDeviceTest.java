package ca.budgetbucket;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.core.app.ActivityScenario;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class TransferDeviceTest {
    void moveBudget() {
        YearMonth month = YearMonth.now();
        try (Ledger ledger = new Ledger(ApplicationProvider.getApplicationContext())) {
            ledger.createBucket("Shopping", Ledger.OPTIONAL);
            ledger.createBucket("Dinner", Ledger.OPTIONAL);
            ledger.createBucket("Rent", Ledger.ESSENTIAL);
            List<Ledger.Bucket> buckets = ledger.readBuckets();
            Ledger.Bucket rent = buckets.get(0), dinner = buckets.get(1), shopping = buckets.get(2);
            List<Ledger.Bucket> targets = new ArrayList<>();
            for (Ledger.Bucket b : buckets) {
                long target = b == dinner ? 30000 : b == rent || b == shopping ? 10000 : 0;
                targets.add(new Ledger.Bucket(b.id, b.name, b.section, target, month));
            }
            ledger.planMonth(month, 50000, targets);
            ledger.recordExpense(Collections.singletonList(new Portion(dinner, 32000)),
                    new Ledger.Expense(32000, System.currentTimeMillis(), "Dinner receipt"));
            ledger.transfer(month, shopping.id, dinner.id, 2000);
            assertThrows(IllegalArgumentException.class,
                    () -> ledger.transfer(month, shopping.id, dinner.id, 8001));
            MonthlyPlan plan = ledger.monthOverrides().get(month);
            assertEquals(Long.valueOf(8000), plan.targets().get(shopping.id));
            assertEquals(Long.valueOf(32000), plan.targets().get(dinner.id));
            assertEquals(dinner.id, ledger.readBuckets().get(1).id);
            assertEquals("Dinner receipt", ledger.readBuckets().get(1).expenses.get(0).note());
            assertEquals(Long.valueOf(30000), MonthlyPlan.resolve(ledger.settings(), ledger.readBuckets(),
                    ledger.monthOverrides(), month.plusMonths(1)).targets().get(dinner.id));
        }
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withText(R.string.move_budget)).perform(scrollTo(), click());
            onView(withText("This month only")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText("From bucket")).perform(click());
            onView(withText("Rent · $100.00 left")).inRoot(isPlatformPopup()).perform(click());
            onView(withText("To bucket")).perform(click());
            onView(withText("Dinner · discretionary")).inRoot(isPlatformPopup()).perform(click());
            onView(withHint("Amount to move")).perform(replaceText("10"), closeSoftKeyboard());
            onView(withText("Move")).perform(click());
            onView(withText("Move money away from essentials?")).check(matches(isDisplayed()));
            onView(withText("Cancel")).perform(click());
            onView(withHint("Amount to move")).check(matches(withText("10")));
            onView(withText("Move")).perform(click());
            onView(withText("Move anyway")).perform(click());
            onView(withText("$320.00 spent of $330.00")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withContentDescription("Edit target for Dinner")).perform(scrollTo(), click());
            onView(withText("This month onward")).perform(scrollTo(), click());
            onView(withText("This month only")).inRoot(isPlatformPopup()).perform(click());
            onView(withHint("Monthly target")).perform(replaceText("300"), closeSoftKeyboard());
            onView(withText("Save")).perform(click());
            onView(withText("$320.00 spent of $300.00")).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }
}
