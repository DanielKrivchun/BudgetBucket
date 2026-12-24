package ca.budgetbucket;

import android.app.DatePickerDialog;
import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static ca.budgetbucket.BucketStyle.*;

/** A single draft stays alive while the user moves between the keypad and nested panels. */
final class ExpenseEntry extends LinearLayout {
    interface Listener {
        void save(List<Portion> parts, Ledger.Expense expense);
        void cancel();
        void reveal();
    }

    private final List<Ledger.Bucket> choices;
    private final Listener listener;
    private final boolean anchored;
    private final String currency;
    private final Ledger.Expense existing;
    private final ZonedDateTime original;
    private LocalDate date;
    private final EditText amount, name, note;
    private final TextView error;
    private List<Share> shares = new ArrayList<>();
    private List<Share> beforeSplit;
    private final TextView difference;
    private Runnable back;

    private final class Share {
        Ledger.Bucket bucket;
        final EditText value = input("Portion amount", true);
        Share(Ledger.Bucket bucket, long cents) {
            this.bucket = bucket;
            if (cents > 0) value.setText(decimal(cents));
            value.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                public void onTextChanged(CharSequence s, int start, int before, int count) {}
                public void afterTextChanged(Editable text) { updateDifference(); }
            });
        }
    }

    ExpenseEntry(Context context, List<Ledger.Bucket> buckets, String currency, Ledger.Bucket selected,
                 History.Item edit, Listener listener) {
        super(context);
        this.listener = listener;
        this.currency = currency;
        anchored = selected != null;
        choices = new ArrayList<>(buckets);
        choices.sort(Comparator.comparingInt((Ledger.Bucket b) -> b.expenses.size()).reversed());
        existing = edit == null ? null : edit.expense();
        original = existing == null ? ZonedDateTime.now()
                : Instant.ofEpochMilli(existing.timestamp()).atZone(ZoneId.systemDefault());
        date = original.toLocalDate();
        setOrientation(VERTICAL);
        setPadding(px(12), px(4), px(12), px(14));
        setBackground(rounded(context, 0xfff2f6ff, 14));
        amount = input("0.00", true);
        amount.setContentDescription("Amount (" + currency + ")");
        amount.setShowSoftInputOnFocus(false);
        amount.setGravity(Gravity.CENTER);
        amount.setTextSize(36);
        amount.setBackground(null);
        amount.setHintTextColor(0xff697b9c);
        weight(amount, 680);
        name = input(context.getString(R.string.name_hint), false);
        note = input(context.getString(R.string.note_hint), false);
        error = new TextView(context);
        difference = new TextView(context);
        difference.setTextColor(INK);
        difference.setPadding(0, px(8), 0, px(8));
        error.setTextColor(0xffac2918);
        error.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        if (edit == null) shares.add(new Share(selected, 0));
        else {
            amount.setText(decimal(existing.cents()));
            name.setText(existing.name());
            note.setText(existing.note());
            for (Portion part : edit.portions()) shares.add(new Share(part.bucket(), part.cents()));
        }
        keypad();
    }

    private int px(int value) { return dp(getContext(), value); }
    private static String decimal(long cents) { return BigDecimal.valueOf(cents, 2).toPlainString(); }

    private EditText input(String hint, boolean number) {
        EditText field = new EditText(getContext());
        field.setSingleLine();
        field.setHint(hint);
        field.setTextSize(16);
        field.setTextColor(INK);
        field.setMinHeight(px(48));
        if (number) field.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return field;
    }

    private Button button(String title, Runnable action) {
        Button button = new Button(getContext(), null, android.R.attr.borderlessButtonStyle);
        button.setText(title);
        button.setTextColor(BLUE);
        button.setTextSize(15);
        weight(button, 550);
        button.setAllCaps(false);
        button.setMinHeight(px(48));
        button.setPadding(px(8), 0, px(8), 0);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void primary(String text, Runnable action) {
        Button save = button(text, action);
        save.setBackgroundResource(R.drawable.action);
        save.setTextColor(0xffffffff);
        save.setMinHeight(px(52));
        LayoutParams params = new LayoutParams(-1, -2);
        params.topMargin = px(8);
        addView(save, params);
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(-1, -2));
        return row;
    }

    private void screen(String title, Runnable previous) {
        if (isAttachedToWindow()) getContext().getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(getWindowToken(), 0);
        // These inputs are nested in rows, so clearing the outer layout alone
        // would leave them attached when returning from the picker.
        detachInput(amount);
        for (Share share : shares) detachInput(share.value);
        removeAllViews();
        back = previous;
        LinearLayout top = row();
        TextView heading = new TextView(getContext());
        heading.setText(title);
        heading.setTextSize(17);
        heading.setTextColor(INK);
        heading.setMinHeight(px(40));
        heading.setGravity(Gravity.CENTER_VERTICAL);
        weight(heading, 620);
        top.addView(heading, new LayoutParams(0, -2, 1));
        if (previous != null) top.addView(button("Back", previous));
        else if (!anchored) top.addView(button("Cancel", listener::cancel));
        error.setVisibility(GONE);
        if (isAttachedToWindow()) post(listener::reveal);
    }

    private static void detachInput(EditText input) {
        if (input.getParent() instanceof LinearLayout row) row.removeView(input);
    }

    void goBack() {
        if (back == null) listener.cancel();
        else back.run();
    }

    private void keypad() {
        screen(existing == null ? "Add expense" : "Edit purchase", null);
        LinearLayout display = row();
        display.setGravity(Gravity.CENTER);
        TextView symbol = new TextView(getContext());
        symbol.setText(java.util.Currency.getInstance(currency).getSymbol(Locale.CANADA));
        symbol.setTextSize(29);
        symbol.setTextColor(INK);
        weight(symbol, 620);
        display.addView(symbol);
        amount.setMaxWidth(px(224));
        display.addView(amount, new LayoutParams(-2, -2));
        if (shares.size() == 1) addView(choose(shares.get(0)), new LayoutParams(-1, -2));
        else addView(button(shares.size() + " buckets · Edit split", this::beginSplit), new LayoutParams(-1, -2));
        LinearLayout actions = row();
        actions.addView(button("Details", this::details), new LayoutParams(0, -2, 1));
        if (choices.size() > 1) actions.addView(button(shares.size() == 1 ? "Split" : "Remove split", () -> {
            if (shares.size() > 1) {
                shares.subList(1, shares.size()).clear();
                shares.get(0).value.setText("");
                keypad();
            } else {
                beginSplit();
            }
        }), new LayoutParams(0, -2, 1));
        for (String keys : new String[]{"123", "456", "789", ".0⌫"}) {
            LinearLayout line = row();
            for (char key : keys.toCharArray()) {
                Button digit = button(String.valueOf(key), () -> type(key));
                if (key == '⌫') digit.setContentDescription("Backspace");
                digit.setTextSize(22);
                digit.setTextColor(INK);
                digit.setBackground(rounded(getContext(), 0xffffffff, 12));
                LayoutParams params = new LayoutParams(0, px(50), 1);
                params.setMargins(px(3), px(3), px(3), px(3));
                line.addView(digit, params);
            }
        }
        addView(error);
        primary("Save", () -> submit(false));
        if (isAttachedToWindow()) amount.requestFocus();
        amount.setSelection(amount.length());
    }

    private void type(char key) {
        int start = Math.max(0, Math.min(amount.getSelectionStart(), amount.getSelectionEnd()));
        int end = Math.max(start, Math.max(amount.getSelectionStart(), amount.getSelectionEnd()));
        if (key == '⌫' && start == end) start = Math.max(0, start - 1);
        String value = key == '⌫' ? "" : String.valueOf(key);
        String text = amount.getText().toString();
        String next = text.substring(0, start) + value + text.substring(end);
        if (key != '⌫' && !next.matches("[0-9]*([.,][0-9]{0,2})?")) return;
        amount.getText().replace(start, end, value);
        amount.setSelection(start + value.length());
        error.setVisibility(GONE);
    }

    private void details() {
        LocalDate savedDate = date;
        String savedName = name.getText().toString();
        String savedNote = note.getText().toString();
        screen("Expense details", () -> {
            date = savedDate;
            name.setText(savedName);
            note.setText(savedNote);
            keypad();
        });
        Button change = button(date.toString(), null);
        change.setOnClickListener(v -> new DatePickerDialog(getContext(), (d, y, m, day) -> {
            date = LocalDate.of(y, m + 1, day);
            change.setText(date.toString());
        }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth()).show());
        addView(change);
        addView(name);
        addView(note);
        primary("Done", this::keypad);
    }

    private Button bucketButton(Ledger.Bucket bucket, Runnable action) {
        Button b = button(bucket == null ? "Choose bucket" : bucket.name + " · " + bucket.section, action);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setTextColor(INK);
        if (bucket != null) {
            b.setCompoundDrawablesRelativeWithIntrinsicBounds(icon(getContext(), bucket.name, 1), null, null, null);
            b.setCompoundDrawablePadding(px(10));
        }
        return b;
    }

    private Button choose(Share share) {
        return bucketButton(share.bucket, () -> picker(share));
    }

    private void picker(Share share) {
        Runnable previous = shares.size() > 1 ? this::split : this::keypad;
        screen("Choose bucket", previous);
        EditText query = input("Search buckets", false);
        addView(query);
        LinearLayout results = new LinearLayout(getContext());
        results.setOrientation(VERTICAL);
        addView(results);
        query.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable text) {
                results.removeAllViews();
                String term = text.toString().trim().toLowerCase(Locale.ROOT);
                for (Ledger.Bucket b : choices) {
                    if (!b.name.toLowerCase(Locale.ROOT).contains(term)) continue;
                    if (shares.stream().anyMatch(s -> s != share && s.bucket != null && s.bucket.id == b.id)) continue;
                    results.addView(bucketButton(b, () -> {
                        share.bucket = b;
                        previous.run();
                    }), new LayoutParams(-1, -2));
                }
                if (results.getChildCount() == 0) {
                    TextView empty = new TextView(getContext());
                    empty.setText(R.string.no_matches);
                    results.addView(empty);
                }
            }
        });
        query.setText("");
    }

    private void beginSplit() {
        try {
            Money.cents(amount.getText().toString());
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }
        beforeSplit = shares;
        shares = new ArrayList<>();
        for (Share saved : beforeSplit) {
            Share copy = new Share(saved.bucket, 0);
            copy.value.setText(saved.value.getText());
            shares.add(copy);
        }
        if (shares.size() == 1) shares.add(new Share(null, 0));
        split();
    }

    private void updateDifference() {
        if (beforeSplit == null) return;
        error.setVisibility(GONE);
        try {
            java.math.BigInteger remainder = java.math.BigInteger.valueOf(Money.cents(amount.getText().toString()));
            for (Share part : shares) {
                if (part.value.length() > 0) remainder = remainder.subtract(
                        java.math.BigInteger.valueOf(Money.cents(part.value.getText().toString())));
            }
            difference.setText(remainder.signum() == 0 ? "Total matched" :
                    Money.format(remainder.abs(), currency) + (remainder.signum() > 0 ? " left to assign" : " over the total"));
        } catch (IllegalArgumentException e) {
            difference.setText(e.getMessage());
        }
    }

    private void split() {
        screen("Split " + amount.getText() + " " + currency, () -> {
            shares = beforeSplit;
            beforeSplit = null;
            keypad();
        });
        for (Share share : shares) {
            addView(choose(share), new LayoutParams(-1, -2));
            share.value.setContentDescription("Portion " + (shares.indexOf(share) + 1));
            LinearLayout line = row();
            line.addView(share.value, new LayoutParams(0, -2, 1));
            if (shares.size() > 2) line.addView(button("Remove", () -> {
                shares.remove(share);
                split();
            }));
        }
        if (shares.size() < choices.size()) addView(button("+ Add bucket", () -> {
            shares.add(new Share(null, 0));
            split();
        }));
        addView(difference);
        updateDifference();
        addView(error);
        primary("Apply split", () -> submit(true));
    }

    private void submit(boolean applyOnly) {
        try {
            long cents = Money.cents(amount.getText().toString());
            List<Portion> parts = new ArrayList<>();
            for (Share share : shares) {
                if (share.bucket == null) { picker(share); return; }
                parts.add(new Portion(share.bucket, shares.size() == 1 ? cents : Money.cents(share.value.getText().toString())));
            }
            Portion.validate(parts, cents);
            if (applyOnly) { beforeSplit = null; keypad(); return; }
            long time = (existing == null ? ZonedDateTime.now() : original).with(date).toInstant().toEpochMilli();
            listener.save(parts, new Ledger.Expense(existing == null ? 0 : existing.id(), cents, time,
                    note.getText().toString().trim(), name.getText().toString().trim()));
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(VISIBLE);
        post(listener::reveal);
    }
}
