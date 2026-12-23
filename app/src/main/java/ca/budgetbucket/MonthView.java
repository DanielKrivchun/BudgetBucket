package ca.budgetbucket;

import java.math.BigInteger;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

final class MonthView {
    final List<Ledger.Bucket> buckets = new ArrayList<>();
    BigInteger spent = BigInteger.ZERO;
    BigInteger overall = BigInteger.ZERO;

    MonthView(List<Ledger.Bucket> all, YearMonth month, String section, ZoneId zone) {
        long start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        for (Ledger.Bucket source : all) {
            Ledger.Bucket bucket = new Ledger.Bucket(source.id, source.name, source.section);
            for (Ledger.Expense entry : source.expenses) {
                if (entry.timestamp() >= start && entry.timestamp() < end) bucket.add(entry);
            }
            overall = overall.add(bucket.total);
            if (section.equals(bucket.section)) {
                spent = spent.add(bucket.total);
                buckets.add(bucket);
            }
        }
        buckets.sort((a, b) -> b.total.compareTo(a.total));
    }
}
