package ca.budgetbucket;

import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

record MonthlyPlan(long income, Map<Long, Long> targets) {
    static MonthlyPlan resolve(Ledger.Settings config, List<Ledger.Bucket> buckets,
                               Map<YearMonth, MonthlyPlan> overrides, YearMonth month) {
        if (overrides.containsKey(month)) return overrides.get(month);
        if (config.from() == null || month.isBefore(config.from())) return null;
        Map<Long, Long> targets = new HashMap<>();
        for (Ledger.Bucket b : buckets) {
            if (b.from != null && !month.isBefore(b.from)) targets.put(b.id, b.target);
        }
        return new MonthlyPlan(config.income(), targets);
    }

    long unallocated() {
        long left = income;
        for (long target : targets.values()) left -= target;
        return left;
    }
}
