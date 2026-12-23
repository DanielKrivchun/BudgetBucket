package ca.budgetbucket;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;

final class History {
    record Item(Ledger.Expense expense, List<Portion> portions) {
        String description(String currency) {
            StringJoiner names = new StringJoiner(" · ");
            for (Portion part : portions) {
                String share = portions.size() == 1 ? "" : " " +
                        Money.format(java.math.BigInteger.valueOf(part.cents()), currency);
                names.add(part.bucket().name + share);
            }
            return names.toString();
        }

        YearMonth month() {
            return YearMonth.from(Instant.ofEpochMilli(expense.timestamp()).atZone(ZoneId.systemDefault()));
        }

        boolean matches(String query, long bucketId, YearMonth filter) {
            return (bucketId == 0 || portions.stream().anyMatch(p -> p.bucket().id == bucketId))
                    && (filter == null || month().equals(filter))
                    && expense.name().toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT));
        }
    }

    final Map<Long, Item> byId = new HashMap<>();
    final List<Item> items = new ArrayList<>();

    History(List<Ledger.Bucket> buckets) {
        for (Ledger.Bucket bucket : buckets) {
            for (Ledger.Expense expense : bucket.expenses) {
                Item previous = byId.get(expense.id());
                List<Portion> parts = previous == null ? new ArrayList<>() : previous.portions();
                parts.add(new Portion(bucket, expense.cents()));
                long total = expense.cents() + (previous == null ? 0 : previous.expense.cents());
                Ledger.Expense purchase = new Ledger.Expense(expense.id(), total,
                        expense.timestamp(), expense.note(), expense.name());
                byId.put(expense.id(), new Item(purchase, parts));
            }
        }
        items.addAll(byId.values());
        items.sort(Comparator.comparingLong((Item i) -> i.expense.timestamp())
                .thenComparingLong(i -> i.expense.id()).reversed());
    }
}
