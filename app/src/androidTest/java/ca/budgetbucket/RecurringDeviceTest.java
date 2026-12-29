package ca.budgetbucket;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class RecurringDeviceTest {
    private final Context context = ApplicationProvider.getApplicationContext();
    private final String database = "rent-" + UUID.randomUUID() + ".db";
    private final ZoneId zone = ZoneId.of("America/Edmonton");

    private Ledger open(String date) {
        return new Ledger(context, database, Clock.fixed(LocalDate.parse(date).atStartOfDay(zone).toInstant(), zone));
    }

    private void expectDates(String today, String... dates) {
        try (Ledger ledger = open(today)) {
            List<Ledger.Expense> rows = ledger.readBuckets().get(0).expenses;
            assertEquals(dates.length, rows.size());
            for (int i = 0; i < dates.length; i++) {
                Ledger.Expense row = rows.get(i);
                assertEquals("Rent", row.name());
                assertEquals(120000, row.cents());
                assertEquals(LocalDate.parse(dates[i]), Instant.ofEpochMilli(row.timestamp()).atZone(zone).toLocalDate());
            }
        }
    }

    @Test public void similarManualExpensesNeverStartASchedule() {
        try (Ledger ledger = open("2028-03-10")) {
            ledger.start(Collections.singletonList(new Ledger.Bucket(0, "Housing", Ledger.ESSENTIAL)));
            Ledger.Bucket bucket = ledger.readBuckets().get(0);
            for (String date : new String[]{"2028-01-01", "2028-02-01", "2028-03-01"}) {
                long time = LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli();
                ledger.recordExpense(Collections.singletonList(new Portion(bucket, 120000)),
                        new Ledger.Expense(0, 120000, time, "", "Rent"));
            }
        }
        expectDates("2028-06-01", "2028-03-01", "2028-02-01", "2028-01-01");
    }

    @Test public void correctionsAndStoppingDoNotRegenerateChargesOrEraseHistory() {
        try (Ledger ledger = open("2028-03-10")) {
            ledger.start(Collections.singletonList(new Ledger.Bucket(0, "Housing", Ledger.ESSENTIAL)));
            Ledger.Bucket bucket = ledger.readBuckets().get(0);
            ledger.schedule(bucket.id, "Rent", 120000, LocalDate.parse("2028-03-03"), Frequency.WEEKLY);
            ledger.remove(ledger.readBuckets().get(0).expenses.get(0).id());
        }
        expectDates("2028-03-11", "2028-03-03");
        try (Ledger ledger = open("2028-03-11")) {
            Ledger.Schedule schedule = ledger.schedules().get(0);
            assertEquals(LocalDate.parse("2028-03-17"), schedule.next());
            ledger.stopSchedule(schedule.id());
        }
        expectDates("2028-05-01", "2028-03-03");
    }

    @Test public void postsOnlyDueRentOnceAcrossRestartsAndMissedMonths() {
        try (Ledger ledger = open("2028-01-01")) {
            ledger.start(Collections.singletonList(new Ledger.Bucket(0, "Housing", Ledger.ESSENTIAL)));
            Ledger.Bucket bucket = ledger.readBuckets().get(0);
            ledger.schedule(bucket.id, "Rent", 120000, LocalDate.parse("2028-01-31"), Frequency.MONTHLY);
            assertEquals(0, ledger.readBuckets().get(0).expenses.size());
        }
        expectDates("2028-01-30");
        expectDates("2028-02-01", "2028-01-31");
        expectDates("2028-02-01", "2028-01-31");
        expectDates("2028-02-29", "2028-02-29", "2028-01-31");
        for (int i = 0; i < 2; i++) {
            expectDates("2028-06-01", "2028-05-31", "2028-04-30", "2028-03-31", "2028-02-29", "2028-01-31");
        }
    }
}
