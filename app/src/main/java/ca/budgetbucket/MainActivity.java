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
import java.time.LocalDate;
import java.time.ZonedDateTime;
import android.app.DatePickerDialog;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import android.view.Gravity;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final DateFormat dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private History history;
    private boolean activity;
    private String search = "";
    private long filterBucket;
    private YearMonth filterMonth;
    private long expanded;
    private long full;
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
        findViewById(R.id.create).setOnClickListener(v -> createBucket());
        findViewById(R.id.settings).setOnClickListener(v -> settings());
        LinearLayout nav = findViewById(R.id.navigation);
        nav.addView(action("Buckets", () -> { activity = false; full = 0; render(); }), 0,
                new LinearLayout.LayoutParams(0, -2, 1));
        stretch(nav, action("Activity", () -> { activity = true; render(); }));
        findViewById(R.id.global).setOnClickListener(v -> {
            if (all.isEmpty()) createBucket();
            else purchase(null);
        });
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
                history = new History(all);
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
        ((TextView) findViewById(R.id.heading)).setText(activity ? "Activity" : "Buckets");
        findViewById(R.id.create).setVisibility(activity ? View.GONE : View.VISIBLE);
        if (activity) {
            activityControls(controls);
            return;
        }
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
                    () -> { sectionKey = key; full = expanded = 0; render(); });
            tab.setSelected(sectionKey.equals(key));
            if (tab.isSelected()) tab.setBackgroundColor(0xffccebdd);
            stretch(tabs, tab);
        }
        MonthView view = new MonthView(all, month, sectionKey, ZoneId.systemDefault());
        if (full != 0) {
            controls.addView(action("‹ All buckets", () -> { full = 0; render(); }));
            for (Ledger.Bucket bucket : view.buckets) if (bucket.id == full) renderBucket(bucket);
            return;
        }
        controls.addView(label(Money.format(view.spent, currency) + " spent", 24));
        controls.addView(label("All buckets · " + Money.format(view.overall, currency), 14));
        if (view.buckets.isEmpty()) showMessage(R.string.empty, () -> createBucket());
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
        add.setOnClickListener(v -> purchase(bucket));
        cards.addView(card);
        if (full == 0) {
            card.getChildAt(0).setOnClickListener(v -> {
                expanded = expanded == bucket.id ? 0 : bucket.id;
                render();
            });
            if (expanded != bucket.id) return;
        }
        if (bucket.expenses.isEmpty()) card.addView(label("No purchases this month", 15));
        int count = full == 0 ? Math.min(5, bucket.expenses.size()) : bucket.expenses.size();
        for (int i = 0; i < count; i++) {
            Ledger.Expense expense = bucket.expenses.get(i);
            expenseRow(card, expense, expense.name().isEmpty() ? expense.note() : expense.name());
        }
        if (full == 0) card.addView(action("View all (" + bucket.expenses.size() + ")", () -> {
            full = bucket.id;
            render();
        }));
    }

    private void expenseRow(LinearLayout parent, Ledger.Expense expense, String description) {
        View row = getLayoutInflater().inflate(R.layout.expense, parent, false);
        ((TextView) row.findViewById(R.id.time)).setText(dates.format(new Date(expense.timestamp())));
        ((TextView) row.findViewById(R.id.amount)).setText(Money.format(BigInteger.valueOf(expense.cents()), currency));
        TextView note = row.findViewById(R.id.note);
        if (description.isEmpty()) note.setVisibility(View.GONE);
        else note.setText(description);
        row.setOnClickListener(v -> details(expense));
        parent.addView(row);
    }

    private void activityControls(LinearLayout controls) {
        LinearLayout top = line(controls);
        EditText query = new EditText(this);
        query.setHint("Search by name");
        query.setSingleLine();
        query.setText(search);
        stretch(top, query);
        top.addView(action("Clear", () -> {
            search = "";
            filterBucket = 0;
            filterMonth = null;
            render();
        }));
        query.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(android.text.Editable s) {
                search = s.toString();
                results();
            }
        });
        LinearLayout filters = line(controls);
        Spinner buckets = bucketPicker(all, filterBucket, "All buckets");
        stretch(filters, buckets);
        List<YearMonth> months = new ArrayList<>();
        if (filterMonth != null) months.add(filterMonth);
        for (History.Item item : history.items) if (!months.contains(item.month())) months.add(item.month());
        months.sort(java.util.Comparator.reverseOrder());
        String[] labels = new String[months.size() + 1];
        labels[0] = "All months";
        for (int i = 0; i < months.size(); i++) labels[i + 1] = months.get(i).toString();
        Spinner periods = spinner(labels, months.indexOf(filterMonth) + 1);
        stretch(filters, periods);
        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> parent) {}
            public void onItemSelected(AdapterView<?> parent, View v, int i, long id) {
                if (!activity || !parent.isAttachedToWindow()) return;
                if (parent == buckets) filterBucket = i == 0 ? 0 : all.get(i - 1).id;
                else filterMonth = i == 0 ? null : months.get(i - 1);
                results();
            }
        };
        buckets.setOnItemSelectedListener(listener);
        periods.setOnItemSelectedListener(listener);
        results();
    }

    private void results() {
        cards.removeAllViews();
        BigInteger total = BigInteger.ZERO;
        int count = 0;
        for (History.Item item : history.items) {
            if (!item.matches(search, filterBucket, filterMonth)) continue;
            Ledger.Expense e = item.expense();
            total = total.add(BigInteger.valueOf(e.cents()));
            count++;
            expenseRow(cards, e, (e.name().isEmpty() ? "" : e.name() + " · ") + item.description(currency));
        }
        cards.addView(label(count == 0 ? "No matches" : count + (count == 1 ? " purchase · " : " purchases · ")
                + Money.format(total, currency), 18), 0);
    }

    private void details(Ledger.Expense row) {
        History.Item item = history.byId.get(row.id());
        Ledger.Expense expense = item.expense();
        editor = new AlertDialog.Builder(this)
                .setTitle(Money.format(BigInteger.valueOf(expense.cents()), currency))
                .setMessage(dates.format(new Date(expense.timestamp())) + "\n" + item.description(currency)
                        + "\n" + expense.name() + "\n" + expense.note())
                .setNeutralButton("Remove", (d, i) -> confirmRemove(expense.id()))
                .setNegativeButton("Close", null)
                .setPositiveButton("Edit", (d, i) -> purchase(item.portions().get(0).bucket(), expense)).show();
    }

    private void confirmRemove(long id) {
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Remove this purchase?")
                .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Remove", null).show();
        editor = dialog;
        dialog.getButton(-1).setOnClickListener(v -> persist(dialog, () -> {
            ledger.remove(id);
            runOnUiThread(() -> findViewById(R.id.undo).setVisibility(View.GONE));
        }, false));
    }

    @Override public void onBackPressed() {
        if (activity) {
            activity = false;
            render();
            return;
        }
        if (full != 0) {
            full = 0;
            render();
        } else super.onBackPressed();
    }

    private EditText field(LinearLayout form, int hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine();
        form.addView(input);
        return input;
    }

    private LinearLayout form() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        form.setPadding(pad, pad / 2, pad, 0);
        return form;
    }

    private AlertDialog showForm(String title, LinearLayout form, int confirm) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        editor = new AlertDialog.Builder(this).setTitle(title).setView(scroll)
                .setNegativeButton(android.R.string.cancel, null).setPositiveButton(confirm, null).create();
        form.getChildAt(0).requestFocus();
        editor.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        editor.show();
        return editor;
    }

    private void createBucket() {
        LinearLayout form = form();
        EditText name = field(form, R.string.bucket_hint);
        Spinner section = spinner(SECTIONS, sectionKey.equals(Ledger.OPTIONAL) ? 0 : 1);
        form.addView(section);
        AlertDialog dialog = showForm(getString(R.string.create_bucket), form, R.string.create);
        dialog.getButton(-1).setOnClickListener(v -> {
            String value = name.getText().toString().trim();
            if (value.isEmpty()) {
                name.setError(getString(R.string.no_name));
                return;
            }
            String key = section.getSelectedItemPosition() == 0 ? Ledger.OPTIONAL : Ledger.ESSENTIAL;
            full = expanded = 0;
            sectionKey = key;
            persist(dialog, () -> ledger.createBucket(value, key), true);
        });
    }

    private Spinner bucketPicker(List<Ledger.Bucket> choices, long selected, String prompt) {
        String[] names = new String[choices.size() + 1];
        names[0] = prompt;
        int index = 0;
        for (int i = 0; i < choices.size(); i++) {
            Ledger.Bucket b = choices.get(i);
            names[i + 1] = b.name + " · " + b.section;
            if (b.id == selected) index = i + 1;
        }
        return spinner(names, index);
    }

    private record ShareField(Spinner bucket, EditText input) {}

    private EditText shareAmount(LinearLayout parent, long cents) {
        EditText input = field(parent, R.string.amount_hint);
        input.setHint("Portion amount");
        input.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (cents > 0) input.setText(java.math.BigDecimal.valueOf(cents, 2).toPlainString());
        return input;
    }

    private void addShare(LinearLayout parent, List<ShareField> fields, List<Ledger.Bucket> choices,
                          Portion part) {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        parent.addView(group);
        Spinner bucket = bucketPicker(choices, part == null ? 0 : part.bucket().id, "Choose bucket");
        group.addView(bucket);
        EditText amount = shareAmount(group, part == null ? 0 : part.cents());
        ShareField share = new ShareField(bucket, amount);
        fields.add(share);
        group.addView(action("Remove portion", () -> {
            fields.remove(share);
            parent.removeView(group);
            if (fields.size() == 1) fields.get(0).input().setVisibility(View.GONE);
        }));
        fields.get(0).input().setVisibility(View.VISIBLE);
        if (part == null) amount.requestFocus();
    }

    private void purchase(Ledger.Bucket selected) {
        purchase(selected, null);
    }

    private void purchase(Ledger.Bucket selected, Ledger.Expense existing) {
        List<Ledger.Bucket> choices = all;
        LinearLayout form = form();
        EditText amount = field(form, R.string.amount_hint);
        amount.setHint("Amount (" + currency + ")");
        amount.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner picker = bucketPicker(choices, selected == null ? 0 : selected.id, "Choose bucket");
        form.addView(picker);
        List<Portion> previous = existing == null ? java.util.Collections.emptyList()
                : history.byId.get(existing.id()).portions();
        List<ShareField> shares = new ArrayList<>();
        EditText first = shareAmount(form, previous.size() > 1 ? previous.get(0).cents() : 0);
        first.setVisibility(View.GONE);
        shares.add(new ShareField(picker, first));
        LinearLayout parts = new LinearLayout(this);
        parts.setOrientation(LinearLayout.VERTICAL);
        form.addView(parts);
        for (int i = 1; i < previous.size(); i++) addShare(parts, shares, choices, previous.get(i));
        form.addView(action("Split", () -> addShare(parts, shares, choices, null)));
        EditText name = field(form, R.string.name_hint);
        EditText note = field(form, R.string.note_hint);
        ZonedDateTime original = existing == null ? ZonedDateTime.now()
                : java.time.Instant.ofEpochMilli(existing.timestamp()).atZone(ZoneId.systemDefault());
        if (existing != null) {
            amount.setText(java.math.BigDecimal.valueOf(existing.cents(), 2).toPlainString());
            name.setText(existing.name());
            note.setText(existing.note());
        }
        LocalDate[] date = {original.toLocalDate()};
        Button change = new Button(this);
        change.setText(date[0].toString());
        change.setOnClickListener(v -> new DatePickerDialog(this, (d, y, m, day) -> {
            date[0] = LocalDate.of(y, m + 1, day);
            change.setText(date[0].toString());
        }, date[0].getYear(), date[0].getMonthValue() - 1, date[0].getDayOfMonth()).show());
        form.addView(change);
        String title = selected == null ? getString(R.string.global) : getString(R.string.add_expense, selected.name);
        AlertDialog dialog = showForm(existing == null ? title : "Edit purchase", form, R.string.save);
        dialog.getButton(-1).setOnClickListener(v -> {
            try {
                long cents = Money.cents(amount.getText().toString());
                List<Portion> portions = new ArrayList<>();
                for (ShareField share : shares) {
                    int index = share.bucket().getSelectedItemPosition() - 1;
                    if (index < 0) {
                        share.bucket().performClick();
                        return;
                    }
                    long value = shares.size() == 1 ? cents : Money.cents(share.input().getText().toString());
                    portions.add(new Portion(choices.get(index), value));
                }
                Portion.validate(portions, cents);
                long time = (existing == null ? ZonedDateTime.now() : original).with(date[0]).toInstant().toEpochMilli();
                Ledger.Expense expense = new Ledger.Expense(existing == null ? 0 : existing.id(), cents, time,
                        note.getText().toString().trim(), name.getText().toString().trim());
                persist(dialog, () -> {
                    long id = ledger.recordExpense(portions, expense);
                    if (existing == null) runOnUiThread(() -> offerUndo(id));
                    else runOnUiThread(() -> findViewById(R.id.undo).setVisibility(View.GONE));
                }, false);
            } catch (IllegalArgumentException e) {
                amount.setError(e.getMessage());
                amount.requestFocus();
            }
        });
    }

    private void offerUndo(long id) {
        Button undo = findViewById(R.id.undo);
        undo.setVisibility(View.VISIBLE);
        undo.setOnClickListener(v -> {
            undo.setVisibility(View.GONE);
            IO.execute(() -> {
                try {
                    ledger.remove(id);
                    load();
                } catch (SQLiteException e) {
                    runOnUiThread(() -> {
                        offerUndo(id);
                        Toast.makeText(this, R.string.save_error, Toast.LENGTH_LONG).show();
                    });
                }
            });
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
