package ca.budgetbucket;

import java.math.BigInteger;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

record MonthlyPlan(long income, Map<Long, Long> targets, SavingsGoal goal, Long actual) {
    MonthlyPlan(long income, Map<Long, Long> targets) {
        this(income, targets, SavingsGoal.NONE, null);
    }

    static MonthlyPlan resolve(Ledger.Settings config, List<Ledger.Bucket> buckets,
                               Map<YearMonth, MonthlyPlan> overrides, YearMonth month) {
        if (overrides.containsKey(month)) return overrides.get(month);
        if (config.from() == null || month.isBefore(config.from())) return null;
        return new MonthlyPlan(config.income(), ongoingTargets(buckets, month), config.goal(), null);
    }

    static Map<Long, Long> ongoingTargets(List<Ledger.Bucket> buckets, YearMonth month) {
        Map<Long, Long> targets = new HashMap<>();
        for (Ledger.Bucket b : buckets) {
            Map.Entry<YearMonth, Long> entry = b.schedule.floorEntry(month);
            if (entry != null) targets.put(b.id, entry.getValue());
        }
        return targets;
    }

    static java.util.Set<YearMonth> boundaries(List<Ledger.Bucket> buckets, YearMonth month) {
        java.util.Set<YearMonth> dates = new java.util.TreeSet<>();
        dates.add(month);
        for (Ledger.Bucket b : buckets) dates.addAll(b.schedule.tailMap(month).keySet());
        return dates;
    }

    MonthlyPlan withTarget(long id, long target) {
        long increase = target - targets.getOrDefault(id, 0L);
        if (target < 0 || increase > Math.max(0, unallocated()))
            throw new IllegalArgumentException("Target exceeds available income.");
        Map<Long, Long> updated = new HashMap<>(targets);
        updated.put(id, target);
        return withTargets(updated);
    }

    MonthlyPlan withTargets(Map<Long, Long> updated) {
        return new MonthlyPlan(income, updated, goal, actual);
    }

    // Ongoing targets can start in different months. Reserve later commitments too.
    long availableForNewBucket(List<Ledger.Bucket> buckets, YearMonth month, boolean thisMonthOnly) {
        if (thisMonthOnly) return unallocated();
        long left = unallocated();
        for (YearMonth date : boundaries(buckets, month)) {
            left = Math.min(left, withTargets(ongoingTargets(buckets, date)).unallocated());
        }
        return left;
    }

    MonthlyPlan withIncome(long projected, SavingsGoal savings, Long confirmed) {
        return new MonthlyPlan(projected, targets, savings, confirmed);
    }

    BigInteger surplus(BigInteger spent) {
        return BigInteger.valueOf(actual == null ? income : actual).subtract(spent);
    }

    private BigInteger leftAtPlan() {
        return surplus(BigInteger.valueOf(income - projectedSavings()));
    }

    BigInteger spendingGap() {
        return leftAtPlan().negate().max(BigInteger.ZERO);
    }

    BigInteger gapIncludingGoal() {
        return BigInteger.valueOf(goal.reserve(income)).subtract(leftAtPlan()).max(BigInteger.ZERO);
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
        return withTargets(updated);
    }

    long unallocated() {
        // A corrected projection can leave targets plus a fixed goal beyond long range.
        return allocationBalance().max(BigInteger.valueOf(Long.MIN_VALUE)).longValue();
    }

    BigInteger allocationBalance() {
        return BigInteger.valueOf(projectedSavings()).subtract(BigInteger.valueOf(goal.reserve(income)));
    }

    long projectedSavings() {
        long left = income;
        for (long target : targets.values()) left -= target;
        return left;
    }
}
