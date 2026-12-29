package ca.budgetbucket;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;

// Run on a fresh, English-language emulator. Only synthetic expenses are added.
@RunWith(AndroidJUnit4.class)
public class TrackingTest {
    private void tap(String text) { onView(allOf(withText(text), isDisplayed())).perform(click()); }
    private void entry(String hint, String value) {
        onView(withHint(hint)).perform(replaceText(value), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
    }
    private void choose(String label, String value) {
        tap(label);
        onView(withText(value)).inRoot(androidx.test.espresso.matcher.RootMatchers.isPlatformPopup()).perform(click());
    }
    private void visible(String text) {
        onView(withText(text)).check(matches(isDisplayed()));
    }

    // Recreation returns before the background ledger read necessarily reaches the UI.
    private void reopen(ActivityScenario<MainActivity> scenario) {
        scenario.recreate();
        long deadline = android.os.SystemClock.uptimeMillis() + 5000;
        java.util.concurrent.atomic.AtomicBoolean loaded = new java.util.concurrent.atomic.AtomicBoolean();
        do {
            scenario.onActivity(activity -> loaded.set(
                    ((android.widget.TextView) activity.findViewById(R.id.tracking)).length() > 0));
            if (loaded.get()) return;
            android.os.SystemClock.sleep(20);
        } while (android.os.SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("Ledger did not load after recreation");
    }

    @Test public void trackOffline() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {

            tap("Restaurants · Discretionary");
            tap("Culture · Discretionary");
            tap("Groceries · Non-discretionary");
            tap("Tracking");
            visible("Restaurants");
            onView(withContentDescription("Add expense to Restaurants")).perform(click());
            visible("7");
            onView(withContentDescription("Collapse Restaurants")).perform(click());
            onView(withText("7")).check(doesNotExist());
            tap("Restaurants");
            visible("No purchases this month");
            onView(withContentDescription("Collapse Restaurants")).perform(click());
            tap("Settings");
            choose("CAD", "EUR");
            tap("Save");
            reopen(scenario);
            visible("TRACKING · EUR");
            tap("Settings");
            choose("EUR", "CAD");
            tap("Save");
            onView(withId(R.id.global)).perform(click());
            for (String digit : new String[]{"1", "8", ".", "5", "0"}) tap(digit);
            tap("Choose bucket");
            entry("Search buckets", "rest");
            tap("Restaurants · discretionary");
            tap("Split");
            tap("Back");
            visible("Restaurants · discretionary");
            tap("Save");
            visible("$18.50 spent");
            onView(withId(R.id.undo)).perform(click());
            visible("$0.00 spent");

            onView(withContentDescription("Add expense to Groceries")).check(doesNotExist());
            tap("Non-discretionary");
            onView(withContentDescription("Add expense to Groceries")).perform(click());
            tap("1"); tap("0"); tap("0");
            tap("Details");
            entry("Name (optional)", "Discard this");
            tap("Back");
            tap("Details");
            onView(withHint("Name (optional)")).check(matches(withText("")));
            entry("Name (optional)", "Market");
            tap("Done");
            tap("Split");
            onView(withContentDescription("Portion 1")).perform(replaceText("70"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            tap("Choose bucket");
            tap("Restaurants · discretionary");
            onView(withContentDescription("Portion 2")).perform(replaceText("29.99"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            visible("$0.01 left to assign");
            tap("Apply split");
            visible("Portions must add up to the purchase.");
            onView(withContentDescription("Portion 2")).perform(replaceText("30"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            tap("Apply split");
            tap("Save");
            visible("$70.00 spent");
            tap("Discretionary");
            visible("$30.00 spent");
            tap("Activity");
            visible("1 purchase · $100.00");
            entry("Search by name", "missing");
            visible("No matches");
            tap("Clear");
            entry("Search by name", "mark");
            choose("All buckets", "Restaurants · discretionary");
            visible("1 purchase · $100.00");
            onView(withId(R.id.note)).perform(click());
            tap("Edit");
            androidx.test.espresso.Espresso.closeSoftKeyboard();
            tap("2 buckets · Edit split");
            tap("Restaurants · discretionary");
            tap("Culture · discretionary");
            tap("Apply split");
            tap("Save");
            visible("No matches");
            tap("Clear");
            visible("1 purchase · $100.00");
            reopen(scenario);
            visible("All buckets · $100.00");
            onView(withText("$30.00")).check(matches(hasSibling(withText("Culture"))));
            onView(withText("$0.00")).check(matches(hasSibling(withText("Restaurants"))));
        }
        new HistoryDeviceTest().previewEditAndRemove();
        new TransferDeviceTest().moveBudget();
        try (Ledger ledger = new Ledger(androidx.test.core.app.ApplicationProvider.getApplicationContext())) {
            ledger.createBucket("Memberships", Ledger.OPTIONAL, 0L, java.time.YearMonth.now());
        }
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            tap("Settings");
            tap("Recurring expenses");
            tap("New schedule");
            entry("Amount", "42");
            entry("Name (optional)", "Book club");
            choose("Choose bucket", "Memberships · discretionary");
            choose("Monthly", "Weekly");
            onView(withText(R.string.schedule)).perform(click());
            tap("Activity");
            entry("Search by name", "Book club");
            visible("1 purchase · $42.00");
            reopen(scenario);
            tap("Activity");
            entry("Search by name", "Book club");
            visible("1 purchase · $42.00");
        }
    }
}
