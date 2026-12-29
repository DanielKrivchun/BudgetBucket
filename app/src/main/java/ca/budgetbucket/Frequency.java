package ca.budgetbucket;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

enum Frequency {
    MONTHLY("Monthly", ChronoUnit.MONTHS),
    WEEKLY("Weekly", ChronoUnit.WEEKS);

    final String label;
    private final ChronoUnit unit;

    Frequency(String label, ChronoUnit unit) {
        this.label = label;
        this.unit = unit;
    }

    LocalDate date(LocalDate start, long index) {
        return start.plus(index, unit);
    }
}
