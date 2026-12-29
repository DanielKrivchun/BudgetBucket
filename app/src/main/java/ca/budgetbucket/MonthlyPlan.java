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
        return new MonthlyPlan(config.income(), ongoingTargets(buckets, month));
    }

    static Map<Long, Long> ongoingTargets(List<Ledger.Bucket> buckets, YearMonth month) {
        Map<Long, Long> targets = new HashMap<>();
        for (Ledger.Bucket b : buckets) {
            if (b.from != null && !month.isBefore(b.from)) targets.put(b.id, b.target);
        }
        return targets;
    }

    MonthlyPlan withTarget(long id, long target) {
        long increase = target - targets.getOrDefault(id, 0L);
        if (target < 0 || increase > Math.max(0, unallocated()))
            throw new IllegalArgumentException("Target exceeds available income.");
        Map<Long, Long> updated = new HashMap<>(targets);
        updated.put(id, target);
        return new MonthlyPlan(income, updated);
    }

    // Ongoing targets can start in different months. Reserve later commitments too.
    long availableForNewBucket(List<Ledger.Bucket> buckets, boolean thisMonthOnly) {
        if (thisMonthOnly) return unallocated();
        long left = income;
        for (Ledger.Bucket b : buckets) {
            if (b.target != null) left -= b.target;
        }
        return left;
    }

    MonthlyPlan transfer(Ledger.Bucket source, long destination, long amount) {
        if (source.id == destination || !targets.containsKey(source.id) || !targets.containsKey(destination))
            throw new IllegalArgumentException("Choose two different buckets with targets.");
        if (amount <= 0 || source.total.add(java.math.BigInteger.valueOf(amount))
                .compareTo(java.math.BigInteger.valueOf(targets.get(source.id))) > 0)
            throw new IllegalArgumentException("Move a positive amount within the source’s remaining budget.");
        Map<Long, Long> updated = new HashMap<>(targets);
        updated.put(source.id, targets.get(source.id) - amount);
        updated.put(destination, targets.get(destination) + amount);
        return new MonthlyPlan(income, updated);
    }

    long unallocated() {
        long left = income;
        for (long target : targets.values()) left -= target;
        return left;
    }
}
