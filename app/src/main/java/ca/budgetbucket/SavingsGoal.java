package ca.budgetbucket;

import java.math.BigDecimal;
import java.math.RoundingMode;

// Value is cents for a fixed goal or hundredths of a percent for a percentage.
record SavingsGoal(long value, boolean percentage) {
    static final SavingsGoal NONE = fixed(0);

    SavingsGoal {
        if (value < 0 || (percentage && value > 10000))
            throw new IllegalArgumentException("Enter a percentage from 0 to 100.");
    }

    static SavingsGoal fixed(long cents) { return new SavingsGoal(cents, false); }
    static SavingsGoal percent(long basisPoints) { return new SavingsGoal(basisPoints, true); }

    long reserve(long projected) {
        if (!percentage) return value;
        return BigDecimal.valueOf(projected).multiply(BigDecimal.valueOf(value, 4))
                .setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
