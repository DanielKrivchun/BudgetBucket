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
    private void tap(String text) { onView(withText(text)).perform(click()); }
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

    @Test public void trackOffline() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {

            tap("Restaurants · Discretionary");
            tap("Culture · Discretionary");
            tap("Groceries · Non-discretionary");
            tap("Continue");
            visible("Restaurants");
            tap("Settings");
            choose("CAD", "EUR");
            tap("Save");
            scenario.recreate();
            visible("TRACKING · EUR");
            tap("Settings");
            choose("EUR", "CAD");
            tap("Save");
            onView(withId(R.id.global)).perform(click());
            entry("Amount (CAD)", "18.50");
            choose("Choose bucket", "Restaurants · discretionary");
            tap("Save");
            visible("$18.50 spent");
            onView(withId(R.id.undo)).perform(click());
            visible("$0.00 spent");

            onView(withContentDescription("Add expense to Groceries")).check(doesNotExist());
            tap("Non-discretionary");
            onView(withContentDescription("Add expense to Groceries")).perform(click());
            entry("Amount (CAD)", "100");
            entry("Name (optional)", "Market");
            tap("Split");
            onView(allOf(withHint("Portion amount"), hasSibling(withHint("Amount (CAD)"))))
                    .perform(replaceText("70"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            choose("Choose bucket", "Restaurants · discretionary");
            onView(allOf(withHint("Portion amount"), not(hasSibling(withHint("Amount (CAD)")))))
                    .perform(replaceText("29.99"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            tap("Save");
            visible("Split");
            onView(allOf(withHint("Portion amount"), not(hasSibling(withHint("Amount (CAD)")))))
                    .perform(replaceText("30"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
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
            choose("Restaurants · discretionary", "Culture · discretionary");
            tap("Save");
            visible("No matches");
            tap("Clear");
            visible("1 purchase · $100.00");
            scenario.recreate();
            visible("All buckets · $100.00");
            onView(withText("$30.00")).check(matches(hasSibling(withText("Culture"))));
            onView(withText("$0.00")).check(matches(hasSibling(withText("Restaurants"))));
        }
        new HistoryDeviceTest().previewEditAndRemove();
    }
}
