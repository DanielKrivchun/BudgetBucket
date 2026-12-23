package ca.budgetbucket;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

record Portion(Ledger.Bucket bucket, long cents) {
    static void validate(List<Portion> parts, long total) {
        Set<Long> seen = new HashSet<>();
        long remaining = total;
        for (Portion part : parts) {
            if (!seen.add(part.bucket.id)) throw new IllegalArgumentException("Choose different buckets.");
            if (part.cents <= 0 || part.cents > remaining)
                throw new IllegalArgumentException("Portions must add up to the purchase.");
            remaining -= part.cents;
        }
        if (parts.isEmpty() || remaining != 0)
            throw new IllegalArgumentException("Portions must add up to the purchase.");
    }
}
