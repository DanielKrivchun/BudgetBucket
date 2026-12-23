package ca.budgetbucket;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;

final class History {
    record Item(Ledger.Expense expense, Ledger.Bucket bucket) {
        YearMonth month() {
            return YearMonth.from(Instant.ofEpochMilli(expense.timestamp()).atZone(ZoneId.systemDefault()));
        }

        boolean matches(String query, long bucketId, YearMonth filter) {
            return (bucketId == 0 || bucket.id == bucketId)
                    && (filter == null || month().equals(filter))
                    && expense.name().toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT));
        }
    }

    final Map<Long, Item> byId = new HashMap<>();
    final List<Item> items = new ArrayList<>();

    History(List<Ledger.Bucket> buckets) {
        for (Ledger.Bucket bucket : buckets) {
            for (Ledger.Expense expense : bucket.expenses) {
                byId.put(expense.id(), new Item(expense, bucket));
            }
        }
        items.addAll(byId.values());
        items.sort(Comparator.comparingLong((Item i) -> i.expense.timestamp())
                .thenComparingLong(i -> i.expense.id()).reversed());
    }
}
