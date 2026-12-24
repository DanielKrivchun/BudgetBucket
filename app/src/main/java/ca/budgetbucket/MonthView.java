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

    BigInteger budget = BigInteger.ZERO;
    BigInteger totalBudget = BigInteger.ZERO;

    static BigInteger unallocated(long income, List<Ledger.Bucket> buckets) {
        BigInteger available = BigInteger.valueOf(income);
        for (Ledger.Bucket bucket : buckets) {
            if (bucket.target == null) throw new IllegalArgumentException("Enter a target for each bucket.");
            available = available.subtract(BigInteger.valueOf(bucket.target));
        }
        return available;
    }

    BigInteger remaining() { return budget.subtract(spent); }
    BigInteger overallRemaining() { return totalBudget.subtract(overall); }

    MonthView(List<Ledger.Bucket> all, YearMonth month, String section, ZoneId zone) {
        this(all, month, section, zone, null);
    }

    MonthView(List<Ledger.Bucket> all, YearMonth month, String section, ZoneId zone, MonthlyPlan plan) {
        long start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        for (Ledger.Bucket source : all) {
            long target = plan != null ? plan.targets().getOrDefault(source.id, 0L)
                    : source.from == null || month.isBefore(source.from) ? 0 : source.target;
            Ledger.Bucket bucket = new Ledger.Bucket(source.id, source.name, source.section, target, source.from);
            totalBudget = totalBudget.add(BigInteger.valueOf(target));
            for (Ledger.Expense entry : source.expenses) {
                if (entry.timestamp() >= start && entry.timestamp() < end) bucket.add(entry);
            }
            overall = overall.add(bucket.total);
            if (section.equals(bucket.section)) {
                budget = budget.add(BigInteger.valueOf(target));
                spent = spent.add(bucket.total);
                buckets.add(bucket);
            }
        }
        buckets.sort((a, b) -> b.total.compareTo(a.total));
    }
}
