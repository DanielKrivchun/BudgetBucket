package ca.budgetbucket;

import android.view.View;
import android.widget.DatePicker;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import org.hamcrest.Matcher;
import java.time.*;
import java.util.Collections;
import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;

public class HistoryDeviceTest {
    private void tap(String text) { onView(allOf(withText(text), isDisplayed())).perform(click()); }
    private void visible(String text) { onView(withText(text)).check(matches(isDisplayed())); }

    void previewEditAndRemove() {
        LocalDate now = LocalDate.now().withDayOfMonth(1);
        LocalDate earlier = now.minusMonths(1);
        try (Ledger ledger = new Ledger(ApplicationProvider.getApplicationContext())) {
            if (!ledger.settings().ready()) ledger.start(Collections.emptyList());
            ledger.createBucket("Books", Ledger.OPTIONAL);
            Ledger.Bucket bucket = ledger.readBuckets().get(0);
            for (int i = 0; i <= 6; i++) {
                long time = (i == 0 ? earlier : now).atStartOfDay(ZoneId.systemDefault())
                        .plusMinutes(i).toInstant().toEpochMilli();
                ledger.recordExpense(Collections.singletonList(new Portion(bucket, 100)),
                        new Ledger.Expense(0, 100, time, "Receipt", "Book " + i));
            }
        }
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            tap("Books");
            visible("Book 6");
            onView(withText("Book 2")).perform(scrollTo());
            onView(withText("Book 1")).check(doesNotExist());
            onView(withText("View all (6)")).perform(scrollTo(), click());
            onView(withText("Book 1")).perform(scrollTo(), click());
            onView(withText(containsString("Receipt"))).check(matches(isDisplayed()));
            tap("Edit");
            onView(withContentDescription("Amount (CAD)")).perform(replaceText("2.50"),
                    androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            tap("Details");
            onView(withText(now.toString())).perform(scrollTo(), click());
            onView(isAssignableFrom(DatePicker.class)).perform(new ViewAction() {
                public Matcher<View> getConstraints() { return isAssignableFrom(DatePicker.class); }
                public String getDescription() { return "Move to previous month"; }
                public void perform(UiController ui, View view) {
                    ((DatePicker) view).updateDate(earlier.getYear(), earlier.getMonthValue() - 1, 1);
                }
            });
            tap("OK");
            tap("Done");
            tap("Save");
            visible("$5.00");
            onView(withContentDescription("Previous month")).perform(click());
            visible("$3.50");
            visible("Book 0");
            tap("Activity");
            onView(withHint("Search by name")).perform(replaceText("Book 0"),
                    androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            tap("Book 0 · Books");
            tap("Remove");
            tap("Remove");
            visible("No matches");
            tap("Clear");
            tap("All months");
            onView(withText(YearMonth.from(earlier).toString()))
                    .inRoot(androidx.test.espresso.matcher.RootMatchers.isPlatformPopup()).perform(click());
            visible("1 purchase · $2.50");
        }
    }
}
