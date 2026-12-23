package ca.budgetbucket;

import android.app.Activity;
import android.app.AlertDialog;
import android.database.sqlite.SQLiteException;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.util.ArrayList;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.math.BigInteger;
import java.text.DateFormat;
import java.util.Date;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import android.view.Gravity;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final DateFormat dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private YearMonth month = YearMonth.now();
    private String sectionKey = Ledger.OPTIONAL;
    private List<Ledger.Bucket> all = new ArrayList<>();
    private String currency = "CAD";
    private static final String[] SECTIONS = {"Discretionary", "Non-discretionary"};
    private Ledger ledger;
    private LinearLayout cards;
    private AlertDialog editor;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ledger = new Ledger(getApplicationContext());
        setContentView(R.layout.home);
        cards = findViewById(R.id.cards);
        findViewById(R.id.create).setOnClickListener(v -> openEditor(null));
        findViewById(R.id.settings).setOnClickListener(v -> settings());
        IO.execute(this::load);
    }

    @Override protected void onDestroy() {
        if (editor != null) editor.dismiss();
        IO.execute(ledger::close);
        super.onDestroy();
    }

    private void load() {
        try {
            Ledger.Settings config = ledger.settings();
            List<Ledger.Bucket> buckets = ledger.readBuckets();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                currency = config.currency();
                ((TextView) findViewById(R.id.tracking)).setText(getString(R.string.tracking, currency));
                if (!config.ready()) {
                    onboarding();
                    return;
                }
                all = buckets;
                render();
            });
        } catch (SQLiteException e) {
            runOnUiThread(() -> showMessage(R.string.load_error, () -> IO.execute(this::load)));
        }
    }

    private Button action(String label, Runnable click) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setAllCaps(false);
        b.setText(label);
        b.setOnClickListener(v -> click.run());
        return b;
    }

    private LinearLayout line(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row);
        return row;
    }

    private void stretch(LinearLayout row, View child) {
        row.addView(child, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private TextView label(String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(0xff172f29);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private void render() {
        LinearLayout controls = findViewById(R.id.controls);
        controls.removeAllViews();
        cards.removeAllViews();
        LinearLayout dates = line(controls);
        Button previous = action("‹", () -> { month = month.minusMonths(1); render(); });
        previous.setContentDescription("Previous month");
        dates.addView(previous);
        stretch(dates, label(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), 18));
        Button next = action("›", () -> { month = month.plusMonths(1); render(); });
        next.setContentDescription("Next month");
        dates.addView(next);
        LinearLayout tabs = line(controls);
        for (String key : new String[]{Ledger.OPTIONAL, Ledger.ESSENTIAL}) {
            Button tab = action(key.equals(Ledger.OPTIONAL) ? SECTIONS[0] : SECTIONS[1],
                    () -> { sectionKey = key; render(); });
            tab.setSelected(sectionKey.equals(key));
            if (tab.isSelected()) tab.setBackgroundColor(0xffccebdd);
            stretch(tabs, tab);
        }
        MonthView view = new MonthView(all, month, sectionKey, ZoneId.systemDefault());
        controls.addView(label(Money.format(view.spent, currency) + " spent", 24));
        controls.addView(label("All buckets · " + Money.format(view.overall, currency), 14));
        if (view.buckets.isEmpty()) showMessage(R.string.empty, () -> openEditor(null));
        for (Ledger.Bucket bucket : view.buckets) renderBucket(bucket);
    }

    private void onboarding() {
        String[] labels = {"Restaurants · Discretionary", "Culture · Discretionary",
                "Shopping · Discretionary", "Groceries · Non-discretionary",
                "Rent · Non-discretionary", "Utilities · Non-discretionary"};
        boolean[] checked = new boolean[labels.length];
        editor = new AlertDialog.Builder(this).setTitle("Choose starter buckets")
                .setMultiChoiceItems(labels, checked, (dialog, i, selected) -> checked[i] = selected)
                .setCancelable(false).setPositiveButton("Continue", null)
                .setNegativeButton("Skip", null).show();
        editor.getButton(-1).setOnClickListener(v -> {
            List<Ledger.Bucket> choices = new ArrayList<>();
            for (int i = 0; i < labels.length; i++) {
                if (checked[i]) choices.add(new Ledger.Bucket(0, labels[i].split(" · ")[0],
                        i < 3 ? Ledger.OPTIONAL : Ledger.ESSENTIAL));
            }
            persist(editor, () -> ledger.start(choices), false);
        });
        editor.getButton(-2).setOnClickListener(v -> persist(editor,
                () -> ledger.start(new ArrayList<>()), false));
    }

    private Spinner spinner(String[] labels, int index) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        spinner.setSelection(index);
        spinner.setMinimumHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        return spinner;
    }

    private void settings() {
        String[] codes = {"CAD", "USD", "EUR", "GBP", "AUD", "NZD", "INR", "MXN", "CHF"};
        Spinner choice = spinner(codes, java.util.Arrays.asList(codes).indexOf(currency));
        editor = new AlertDialog.Builder(this).setTitle("Settings · Primary currency")
                .setMessage("Changes the currency label for all amounts. No exchange rate is applied.")
                .setView(choice).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save, null).show();
        editor.getButton(-1).setOnClickListener(v -> {
            String code = (String) choice.getSelectedItem();
            persist(editor, () -> ledger.setCurrency(code), false);
        });
    }

    private void showMessage(int message, Runnable action) {
        cards.removeAllViews();
        TextView text = new TextView(this);
        text.setBackgroundResource(R.drawable.card);
        text.setText(message);
        text.setTextSize(17);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        text.setPadding(pad, pad, pad, pad);
        text.setOnClickListener(v -> action.run());
        cards.addView(text);
    }

    private void renderBucket(Ledger.Bucket bucket) {
        LinearLayout card = (LinearLayout) getLayoutInflater().inflate(R.layout.bucket, cards, false);
        ((TextView) card.findViewById(R.id.name)).setText(bucket.name);
        ((TextView) card.findViewById(R.id.total)).setText(Money.format(bucket.total, currency));
        Button add = card.findViewById(R.id.add);
        add.setContentDescription(getString(R.string.add_expense, bucket.name));
        add.setOnClickListener(v -> openEditor(bucket));
        for (Ledger.Expense expense : bucket.expenses) {
            View row = getLayoutInflater().inflate(R.layout.expense, card, false);
            ((TextView) row.findViewById(R.id.time)).setText(dates.format(new Date(expense.timestamp())));
            ((TextView) row.findViewById(R.id.amount)).setText(Money.format(BigInteger.valueOf(expense.cents()), currency));
            TextView note = row.findViewById(R.id.note);
            if (expense.note().isEmpty()) note.setVisibility(View.GONE);
            else note.setText(expense.note());
            card.addView(row);
        }
        cards.addView(card);
    }

    private EditText field(LinearLayout form, int hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine();
        form.addView(input);
        return input;
    }

    // A null bucket creates a bucket; otherwise the purchase belongs to that bucket.
    private void openEditor(Ledger.Bucket bucket) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        form.setPadding(pad, pad / 2, pad, 0);
        EditText primary = field(form, bucket == null ? R.string.bucket_hint : R.string.amount_hint);
        EditText note = bucket == null ? null : field(form, R.string.note_hint);
        Spinner section = spinner(SECTIONS, sectionKey.equals(Ledger.OPTIONAL) ? 0 : 1);
        if (bucket == null) form.addView(section);
        if (bucket != null) {
            primary.setHint("Amount (" + currency + ")");
            // Request a keypad without silently stripping invalid characters from pasted input.
            primary.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(bucket == null ? getString(R.string.create_bucket) : getString(R.string.add_expense, bucket.name))
                .setView(form)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(bucket == null ? R.string.create : R.string.save, null)
                .create();
        editor = dialog;
        primary.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
        Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setOnClickListener(v -> {
            String value = primary.getText().toString().trim();
            if (bucket == null) {
                if (value.isEmpty()) {
                    primary.setError(getString(R.string.no_name));
                    return;
                }
                String key = section.getSelectedItemPosition() == 0 ? Ledger.OPTIONAL : Ledger.ESSENTIAL;
                sectionKey = key;
                persist(dialog, () -> ledger.createBucket(value, key), true);
            } else {
                try {
                    Ledger.Expense expense = new Ledger.Expense(Money.cents(value),
                            System.currentTimeMillis(), note.getText().toString().trim());
                    persist(dialog, () -> ledger.recordExpense(bucket.id, expense), false);
                } catch (IllegalArgumentException e) {
                    primary.setError(e.getMessage());
                    primary.requestFocus();
                }
            }
        });
    }

    private void persist(AlertDialog dialog, Runnable write, boolean newBucket) {
        dialog.setCancelable(false);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        IO.execute(() -> {
            try {
                write.run();
            } catch (SQLiteException e) {
                runOnUiThread(() -> {
                    dialog.setCancelable(true);
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                    Toast.makeText(this, R.string.save_error, Toast.LENGTH_LONG).show();
                });
                return;
            }
            runOnUiThread(() -> {
                dialog.dismiss();
                if (newBucket) ((ScrollView) findViewById(R.id.scroll)).scrollTo(0, 0);
            });
            load();
        });
    }
}
