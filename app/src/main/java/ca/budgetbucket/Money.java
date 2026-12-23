package ca.budgetbucket;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Pattern;

final class Money {
    private static final Pattern AMOUNT = Pattern.compile("(?:[0-9]+(?:[.,][0-9]{1,2})?|[.,][0-9]{1,2})");

    static long cents(String input) {
        String value = input.trim();
        if (!AMOUNT.matcher(value).matches()) {
            throw new IllegalArgumentException("Enter an amount with up to two decimal places.");
        }
        try {
            long cents = new BigDecimal(value.replace(',', '.')).movePointRight(2).longValueExact();
            if (cents > 0) return cents;
            throw new IllegalArgumentException("Enter an amount greater than zero.");
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Amount is too large.", e);
        }
    }

    static String format(BigInteger cents) {
        return format(cents, "CAD");
    }

    static String format(BigInteger cents, String code) {
        NumberFormat format = NumberFormat.getCurrencyInstance(Locale.CANADA);
        format.setCurrency(java.util.Currency.getInstance(code));
        return format.format(new BigDecimal(cents, 2));
    }
}
