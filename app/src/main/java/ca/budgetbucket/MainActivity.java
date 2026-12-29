package ca.budgetbucket;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.database.sqlite.SQLiteException;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DateFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static ca.budgetbucket.BucketStyle.*;

public class MainActivity extends Activity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final DateFormat dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private History history;
    private boolean activity;
    private String search = "";
    private long filterBucket;
    private YearMonth filterMonth;
    private LinearLayout openCard;
    private View panel;
    private ExpenseEntry entry;
    private ValueAnimator unfolding;
    private boolean saving;
    private boolean restoreUndo;
    private long full;
    private YearMonth month = YearMonth.now();
    private String sectionKey = Ledger.OPTIONAL;
    private List<Ledger.Bucket> all = new ArrayList<>();
    private Ledger.Settings config;
    private Map<YearMonth, MonthlyPlan> overrides;
    private MonthlyPlan plan;
    private String currency = "CAD";
    private static final String[] SECTIONS = {"Discretionary", "Non-discretionary"};
    private Ledger ledger;
    private LinearLayout cards;
    private AlertDialog editor;
    private List<Ledger.Schedule> schedules = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ledger = new Ledger(getApplicationContext());
        setContentView(R.layout.home);
        cards = findViewById(R.id.cards);
        findViewById(R.id.create).setOnClickListener(v -> createBucket());
        findViewById(R.id.settings).setOnClickListener(v -> settings());
        LinearLayout nav = findViewById(R.id.navigation);
        nav.addView(action(getString(R.string.buckets), () -> { activity = false; full = 0; render(); }), 0,
                new LinearLayout.LayoutParams(0, -2, 1));
        stretch(nav, action("Activity", () -> { activity = true; render(); }));
        findViewById(R.id.global).setOnClickListener(v -> {
            if (all.isEmpty()) createBucket();
            else if (entry == null) purchase(null, null, null);
        });
        IO.execute(this::load);
    }

    @Override protected void onRestart() {
        super.onRestart();
        LocalDate today = LocalDate.now();
        if (schedules.stream().anyMatch(s -> !s.next().isAfter(today))) IO.execute(this::resumeSchedules);
    }

    private void resumeSchedules() {
        try {
            ledger.catchUp();
            load();
        } catch (SQLiteException e) {
            runOnUiThread(() -> showMessage(R.string.load_error, () -> IO.execute(this::resumeSchedules)));
        }
    }

    @Override protected void onDestroy() {
        if (editor != null) editor.dismiss();
        IO.execute(ledger::close);
        super.onDestroy();
    }

    private void load() {
        try {
            Ledger.Settings config = ledger.settings();
            List<Ledger.Schedule> savedSchedules = ledger.schedules();
            List<Ledger.Bucket> buckets = ledger.readBuckets();
            Map<YearMonth, MonthlyPlan> savedPlans = ledger.monthOverrides();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                currency = config.currency();
                ((TextView) findViewById(R.id.tracking)).setText(getString(
                        config.budgeting() ? R.string.budgeting : R.string.tracking, currency));
                this.config = config;
                schedules = savedSchedules;
                overrides = savedPlans;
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
        b.setTextColor(BLUE);
        b.setPadding(dp(this, 5), 0, dp(this, 5), 0);
        b.setMinimumWidth(0);
        b.setMinWidth(0);
        b.setMinHeight(dp(this, 48));
        weight(b, 550);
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
        view.setTextColor(INK);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private boolean hasVisiblePlan() {
        return config != null && config.budgeting() && plan != null;
    }

    private void render() {
        if (config == null) return;
        collapse();
        plan = MonthlyPlan.resolve(config, all, overrides, month);
        LinearLayout filters = findViewById(R.id.filters);
        filters.removeAllViews();
        LinearLayout controls = findViewById(R.id.controls);
        controls.removeAllViews();
        cards.removeAllViews();
        ((TextView) findViewById(R.id.heading)).setText(activity ? "Activity" : "Budget Bucket");
        findViewById(R.id.create).setVisibility(activity ? View.GONE : View.VISIBLE);
        if (activity) {
            activityControls(filters);
            return;
        }
        LinearLayout dates = line(controls);
        Button previous = action("‹", () -> { month = month.minusMonths(1); render(); });
        previous.setContentDescription("Previous month");
        previous.setTextColor(0xffffffff);
        previous.setTextSize(26);
        dates.addView(previous, dp(this, 48), -2);
        TextView period = label(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), 16);
        period.setTextColor(0xffffffff);
        stretch(dates, period);
        Button next = action("›", () -> { month = month.plusMonths(1); render(); });
        next.setContentDescription("Next month");
        next.setTextColor(0xffffffff);
        next.setTextSize(26);
        dates.addView(next, dp(this, 48), -2);
        LinearLayout tabs = line(controls);
        for (String key : new String[]{Ledger.OPTIONAL, Ledger.ESSENTIAL}) {
            Button tab = action(key.equals(Ledger.OPTIONAL) ? SECTIONS[0] : SECTIONS[1],
                    () -> { sectionKey = key; full = 0; render(); });
            tab.setSelected(sectionKey.equals(key));
            tab.setTextSize(14);
            tab.setTextColor(tab.isSelected() ? 0xffffffff : 0xffdce6ff);
            if (tab.isSelected()) {
                tab.setBackground(rounded(this, 0x30ffffff, 12));
                weight(tab, 660);
            }
            stretch(tabs, tab);
        }
        MonthView view = new MonthView(all, month, sectionKey, ZoneId.systemDefault(),
                hasVisiblePlan() ? plan.targets() : java.util.Collections.emptyMap());
        if (config.budgeting() && plan == null)
            filters.addView(action("Set monthly plan", () -> showPlanForm(all, null, ledger::planMonth)));
        if (hasVisiblePlan() && plan.targets().size() > 1)
            filters.addView(action(getString(R.string.move_budget), this::moveBudget));
        if (full != 0) {
            filters.addView(action("‹ All buckets", () -> { full = 0; render(); }));
            for (Ledger.Bucket bucket : view.buckets) if (bucket.id == full) renderBucket(bucket);
            return;
        }
        boolean planned = hasVisiblePlan();
        TextView spent = label(planned ? balance(view.remaining()) : Money.format(view.spent, currency) + " spent", 34);
        spent.setGravity(Gravity.START);
        spent.setPadding(0, dp(this, 12), 0, dp(this, 4));
        spent.setTextColor(0xffffffff);
        spent.setLetterSpacing(-0.035f);
        weight(spent, 710);
        controls.addView(spent);
        if (planned) {
            summary(controls, breakdown(view.spent, view.budget));
            String total = Money.format(view.totalBudget, currency);
            summary(controls, "All buckets · " + (view.overallRemaining().signum() < 0
                    ? balance(view.overallRemaining()) + " on " + total
                    : balance(view.overallRemaining()) + " of " + total));
            incomeSummary(controls, view.overall);
            filters.addView(action("Income and savings", this::editIncome));
        } else {
            summary(controls, "All buckets · " + Money.format(view.overall, currency));
        }
        if (view.buckets.isEmpty()) showMessage(R.string.empty, this::createBucket);
        for (Ledger.Bucket bucket : view.buckets) renderBucket(bucket);
    }

    private void incomeSummary(LinearLayout controls, BigInteger spent) {
        BigInteger left = plan.allocationBalance();
        summary(controls, getString(left.signum() < 0 ? R.string.over_income : R.string.unallocated,
                Money.format(left.abs(), currency)));
        summary(controls, "Projected savings at plan: " + Money.format(BigInteger.valueOf(plan.projectedSavings()), currency));
        boolean estimated = plan.actual() == null;
        summary(controls, (estimated ? "Estimated" : "Confirmed") + " income less spending: "
                + Money.format(plan.surplus(spent), currency));
        String prefix = estimated ? "Projected " : "";
        if (plan.spendingGap().signum() > 0)
            summary(controls, prefix + "Spending shortfall: " + Money.format(plan.spendingGap(), currency));
        if (plan.goal().reserve(plan.income()) > 0 && plan.gapIncludingGoal().signum() > 0)
            summary(controls, prefix + "Total gap including goal: " + Money.format(plan.gapIncludingGoal(), currency));
    }

    private String balance(BigInteger remaining) {
        return Money.format(remaining.abs(), currency) + (remaining.signum() < 0 ? " over" : " left");
    }

    private String breakdown(BigInteger spent, BigInteger budget) {
        return Money.format(spent, currency) + " spent of " + Money.format(budget, currency);
    }

    private void summary(LinearLayout controls, String text) {
        TextView overall = label(text, 14);
        overall.setGravity(Gravity.START);
        overall.setTextColor(0xffe4ecff);
        controls.addView(overall);
    }

    private void onboarding() {
        onboarding(new boolean[6]);
    }

    private void onboarding(boolean[] checked) {
        String[] labels = {"Restaurants · Discretionary", "Culture · Discretionary",
                "Shopping · Discretionary", "Groceries · Non-discretionary",
                "Rent · Non-discretionary", "Utilities · Non-discretionary"};
        editor = new AlertDialog.Builder(this).setTitle("Choose starter buckets")
                .setMultiChoiceItems(labels, checked, (dialog, i, selected) -> checked[i] = selected)
                .setCancelable(false).setPositiveButton("Tracking", null)
                .setNeutralButton("Budgeting", null)
                .setNegativeButton("Skip", null).show();
        View.OnClickListener start = v -> {
            List<Ledger.Bucket> choices = new ArrayList<>();
            for (int i = 0; i < labels.length; i++) {
                if (checked[i]) choices.add(new Ledger.Bucket(0, labels[i].split(" · ")[0],
                        i < 3 ? Ledger.OPTIONAL : Ledger.ESSENTIAL));
            }
            if (v == editor.getButton(-3)) {
                editor.dismiss();
                showPlanForm(choices, () -> onboarding(checked),
                        (period, amount, planned, goal) -> ledger.start(planned, amount, period, goal));
            } else {
                persist(editor, () -> ledger.start(choices), false);
            }
        };
        editor.getButton(-1).setOnClickListener(start);
        editor.getButton(-3).setOnClickListener(start);
        editor.getButton(-2).setOnClickListener(v -> persist(editor,
                () -> ledger.start(new ArrayList<>()), false));
    }

    private EditText allocationField(LinearLayout form, String title, int hint) {
        TextView caption = label(title, 14);
        caption.setGravity(Gravity.START);
        form.addView(caption);
        EditText input = field(form, hint);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setContentDescription(title);
        return input;
    }

    private interface SavePlan {
        void save(YearMonth month, long income, List<Ledger.Bucket> buckets, SavingsGoal goal);
    }

    private void showPlanForm(List<Ledger.Bucket> choices, Runnable returnToSetup, SavePlan savePlan) {
        LinearLayout form = form();
        EditText projected = allocationField(form, "Projected monthly income", R.string.income);
        GoalFields savings = new GoalFields(form, SavingsGoal.NONE);
        List<EditText> targets = new ArrayList<>();
        for (Ledger.Bucket b : choices) targets.add(allocationField(form, b.name, R.string.target));
        TextView status = label("", 15);
        form.addView(status);
        YearMonth from = month;
        AlertDialog dialog = showForm(from.format(DateTimeFormatter.ofPattern("MMMM yyyy")) + " · " + currency,
                form, R.string.start_plan);
        if (returnToSetup != null) dialog.setOnCancelListener(d -> returnToSetup.run());
        dialog.getButton(-2).setOnClickListener(v -> dialog.cancel());
        android.text.TextWatcher watcher = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(android.text.Editable s) {
                try {
                    long income = Money.allocation(projected.getText().toString());
                    BigInteger left = BigInteger.valueOf(income - savings.read().reserve(income));
                    for (EditText target : targets) {
                        String value = target.getText().toString();
                        if (!value.isEmpty()) left = left.subtract(BigInteger.valueOf(Money.allocation(value)));
                    }
                    status.setText(getString(left.signum() < 0 ? R.string.over_income : R.string.unallocated,
                            Money.format(left.abs(), currency)));
                    status.setTextColor(left.signum() < 0 ? 0xffb42318 : BLUE);
                } catch (IllegalArgumentException e) {
                    status.setText("");
                }
            }
        };
        savings.amount.addTextChangedListener(watcher);
        savings.onChange = () -> watcher.afterTextChanged(null);
        projected.addTextChangedListener(watcher);
        for (EditText target : targets) target.addTextChangedListener(watcher);
        dialog.getButton(-1).setOnClickListener(v -> {
            EditText current = projected;
            try {
                long amount = Money.allocation(projected.getText().toString());
                current = savings.amount;
                SavingsGoal goal = savings.read();
                List<Ledger.Bucket> planned = new ArrayList<>();
                for (int i = 0; i < choices.size(); i++) {
                    Ledger.Bucket b = choices.get(i);
                    current = targets.get(i);
                    planned.add(new Ledger.Bucket(b.id, b.name, b.section,
                            Money.allocation(current.getText().toString()), from));
                }
                if (MonthView.unallocated(amount - goal.reserve(amount), planned).signum() < 0)
                    throw new IllegalArgumentException("Targets exceed income available after savings.");
                persist(dialog, () -> savePlan.save(from, amount, planned, goal), false);
            } catch (IllegalArgumentException e) {
                current.requestFocus();
                current.setError(e.getMessage());
            }
        });
    }

    private static String decimal(long value) {
        return BigDecimal.valueOf(value, 2).toPlainString();
    }

    private final class GoalFields {
        private static final int NONE = 0, FIXED = 1, PERCENT = 2;
        final Spinner type;
        final EditText amount;
        Runnable onChange;

        GoalFields(LinearLayout form, SavingsGoal goal) {
            int index = goal.percentage() ? PERCENT : goal.value() == 0 ? NONE : FIXED;
            type = spinner(new String[]{"No savings goal", "Fixed savings goal", "% of projected income"}, index);
            type.setContentDescription("Savings goal");
            form.addView(type);
            amount = field(form, R.string.goal);
            amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            if (index != NONE) amount.setText(decimal(goal.value()));
            show(index);
            type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    show(position);
                    if (onChange != null) onChange.run();
                }
                public void onNothingSelected(AdapterView<?> parent) {}
            });
        }

        void show(int position) {
            amount.setVisibility(position == NONE ? View.GONE : View.VISIBLE);
            amount.setHint(position == PERCENT ? R.string.percent : R.string.goal);
            amount.setContentDescription(amount.getHint());
        }

        SavingsGoal read() {
            int index = type.getSelectedItemPosition();
            if (index == NONE) return SavingsGoal.NONE;
            long value = Money.allocation(amount.getText().toString());
            return index == PERCENT ? SavingsGoal.percent(value) : SavingsGoal.fixed(value);
        }
    }

    private void editIncome() {
        YearMonth selected = month;
        LinearLayout form = form();
        EditText projected = allocationField(form, "Projected monthly income", R.string.income);
        projected.setText(decimal(plan.income()));
        EditText confirmed = allocationField(form, "Confirmed actual income", R.string.actual);
        if (plan.actual() != null) confirmed.setText(decimal(plan.actual()));
        GoalFields savings = new GoalFields(form, plan.goal());
        form.addView(label("Only this month changes. Bucket targets stay the same.", 14));
        AlertDialog dialog = showForm(selected.format(DateTimeFormatter.ofPattern("MMMM yyyy")) + " · " + currency,
                form, R.string.save);
        dialog.getButton(-1).setOnClickListener(v -> {
            EditText current = projected;
            try {
                long income = Money.allocation(projected.getText().toString());
                current = confirmed;
                String value = confirmed.getText().toString().trim();
                Long actual = value.isEmpty() ? null : Money.allocation(value);
                current = savings.amount;
                SavingsGoal goal = savings.read();
                persist(dialog, () -> ledger.updateIncome(selected, income, goal, actual), false);
            } catch (IllegalArgumentException e) {
                current.requestFocus();
                current.setError(e.getMessage());
            }
        });
    }

    private Spinner spinner(String[] labels, int index) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        spinner.setSelection(index);
        spinner.setMinimumHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        return spinner;
    }

    private void settings() {
        if (config == null) return;
        boolean budgeting = config.budgeting();
        String[] codes = {"CAD", "USD", "EUR", "GBP", "AUD", "NZD", "INR", "MXN", "CHF"};
        Spinner choice = spinner(codes, java.util.Arrays.asList(codes).indexOf(currency));
        LinearLayout form = form();
        form.addView(action(budgeting ? "Switch to Tracking" : "Switch to Budgeting", () -> {
            if (!budgeting && plan == null) {
                editor.dismiss();
                showPlanForm(all, null, ledger::planMonth);
            } else {
                boolean enabled = !budgeting;
                persist(editor, () -> ledger.setBudgeting(enabled), false);
            }
        }));
        if (hasVisiblePlan() && !activity) {
            form.addView(action("Reset monthly plan", this::previewReset));
        }
        if (!all.isEmpty()) form.addView(action("Recurring expenses", this::showSchedules));
        form.addView(label("Primary currency", 16));
        form.addView(choice);
        form.addView(label("Changes labels only. No exchange rate is applied.", 13));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        editor = new AlertDialog.Builder(this).setTitle("Settings")
                .setView(scroll).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save, null).show();
        editor.getButton(-1).setOnClickListener(v -> {
            String code = (String) choice.getSelectedItem();
            persist(editor, () -> ledger.setCurrency(code), false);
        });
    }

    private void showSchedules() {
        editor.dismiss();
        LinearLayout form = form();
        form.addView(action("New schedule", this::newSchedule));
        if (schedules.isEmpty()) form.addView(label("No scheduled expenses", 16));
        for (Ledger.Schedule s : schedules) {
            String title = s.name().isEmpty() ? s.bucket().name : s.name() + " · " + s.bucket().name;
            form.addView(label(title, 16));
            form.addView(label(Money.format(BigInteger.valueOf(s.cents()), currency) + " · "
                    + s.frequency().label + " · Next " + s.next(), 14));
            form.addView(action("Stop repeating", () -> {
                editor.dismiss();
                editor = new AlertDialog.Builder(this).setTitle("Stop repeating " + title + "?")
                        .setMessage("Past purchases will stay in your history.")
                        .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Stop", null).show();
                AlertDialog confirm = editor;
                confirm.getButton(-1).setOnClickListener(v -> persist(confirm, () -> ledger.stopSchedule(s.id()), false));
            }));
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        editor = new AlertDialog.Builder(this).setTitle("Recurring expenses").setView(scroll)
                .setNegativeButton("Close", null).show();
    }

    private void newSchedule() {
        editor.dismiss();
        LinearLayout form = form();
        EditText amount = allocationField(form, "Amount (" + currency + ")", R.string.amount_hint);
        EditText name = field(form, R.string.name_hint);
        List<Ledger.Bucket> choices = all;
        Spinner bucket = bucketPicker(choices, 0, "Choose bucket");
        form.addView(bucket);
        form.addView(label("Start date", 14));
        Button date = new Button(this);
        date.setText(LocalDate.now().toString());
        date.setOnClickListener(v -> {
            LocalDate start = LocalDate.parse(date.getText());
            new android.app.DatePickerDialog(this,
                    (picker, year, m, day) -> date.setText(LocalDate.of(year, m + 1, day).toString()),
                    start.getYear(), start.getMonthValue() - 1, start.getDayOfMonth()).show();
        });
        form.addView(date);
        form.addView(label("Frequency", 14));
        Frequency[] options = Frequency.values();
        String[] labels = new String[options.length];
        for (int i = 0; i < options.length; i++) labels[i] = options[i].label;
        Spinner frequency = spinner(labels, 0);
        form.addView(frequency);
        form.addView(label("All dates through today will be recorded now. Future dates post when you open the app.", 13));
        AlertDialog dialog = showForm("New schedule", form, R.string.schedule);
        dialog.getButton(-1).setOnClickListener(v -> {
            long cents;
            try {
                cents = Money.cents(amount.getText().toString());
            } catch (IllegalArgumentException error) {
                amount.requestFocus();
                amount.setError(error.getMessage());
                return;
            }
            if (bucket.getSelectedItemPosition() == 0) {
                bucket.performClick();
                return;
            }
            long id = choices.get(bucket.getSelectedItemPosition() - 1).id;
            String title = name.getText().toString().trim();
            LocalDate start = LocalDate.parse(date.getText());
            Frequency repeat = options[frequency.getSelectedItemPosition()];
            persist(dialog, () -> ledger.schedule(id, title, cents, start, repeat), false);
        });
    }

    private void previewReset() {
        editor.dismiss();
        YearMonth selected = month;
        String period = selected.format(DateTimeFormatter.ofPattern("MMMM yyyy"));
        String message = "Clear projected income (" + Money.format(BigInteger.valueOf(plan.income()), currency)
                + "), confirmed income, the savings goal and all bucket targets ("
                + Money.format(BigInteger.valueOf(plan.income() - plan.projectedSavings()), currency)
                + ") in both sections for " + period + " only. Buckets, purchases, history and other months stay unchanged.";
        editor = new AlertDialog.Builder(this).setTitle("Reset " + period + "?")
                .setMessage(message).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Reset plan", null).show();
        AlertDialog dialog = editor;
        dialog.getButton(-1).setOnClickListener(v -> persist(dialog, () -> ledger.resetPlan(selected), false));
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
        TextView total = card.findViewById(R.id.total);
        boolean planned = hasVisiblePlan() && plan.targets().containsKey(bucket.id);
        if (hasVisiblePlan() && !planned) {
            card.addView(action("Set target", () -> assignTarget(bucket)), 1);
        }
        total.setText(planned ? balance(bucket.remaining()) : Money.format(bucket.total, currency));
        if (planned) {
            if (bucket.remaining().signum() < 0) total.setTextColor(0xffb42318);
            TextView detail = label(breakdown(bucket.total, BigInteger.valueOf(bucket.target)), 13);
            detail.setTextColor(0xff53617a);
            detail.setGravity(Gravity.START);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(this, 12), 0, 0, 0);
            stretch(row, detail);
            Button edit = action("Edit target", () -> assignTarget(bucket));
            edit.setContentDescription("Edit target for " + bucket.name);
            row.addView(edit);
            card.addView(row, 1);
        }
        weight(card.findViewById(R.id.name), 510);
        weight(card.findViewById(R.id.total), 650);
        double fill = !planned ? 1 : bucket.target == 0 ? 0 : bucket.remaining().doubleValue() / bucket.target;
        ((ImageView) card.findViewById(R.id.icon)).setImageDrawable(icon(this, bucket.name, fill));
        setOpen(card, false);
        card.findViewById(R.id.add).setOnClickListener(v -> {
            if (openCard == card) collapse();
            else purchase(bucket, null, card);
        });
        cards.addView(card);
        if (full != 0) {
            historyRows(card, bucket);
            return;
        }
        card.getChildAt(0).setOnClickListener(v -> {
            if (openCard == card) { collapse(); return; }
            collapse();
            LinearLayout preview = new LinearLayout(this);
            preview.setOrientation(LinearLayout.VERTICAL);
            preview.setPadding(dp(this, 12), 0, dp(this, 12), dp(this, 8));
            historyRows(preview, bucket);
            preview.addView(action("Add expense", () -> purchase(bucket, null, card)));
            open(card, preview);
        });
    }

    private void historyRows(LinearLayout parent, Ledger.Bucket bucket) {
        if (bucket.expenses.isEmpty()) parent.addView(label("No purchases this month", 15));
        int count = full == 0 ? Math.min(5, bucket.expenses.size()) : bucket.expenses.size();
        for (int i = 0; i < count; i++) {
            Ledger.Expense expense = bucket.expenses.get(i);
            expenseRow(parent, expense, expense.name().isEmpty() ? expense.note() : expense.name());
        }
        if (full == 0) parent.addView(action("View all (" + bucket.expenses.size() + ")", () -> {
            full = bucket.id;
            render();
        }));
    }

    private void setOpen(LinearLayout card, boolean open) {
        TextView name = card.findViewById(R.id.name);
        Button add = card.findViewById(R.id.add);
        add.setContentDescription(open ? "Collapse " + name.getText() : getString(R.string.add_expense, name.getText()));
        add.setText(open ? "−" : "+");
        add.setTextColor(open ? 0xffffffff : BLUE);
        add.setBackground(toggle(this, open));
        card.setBackground(open ? rounded(this, 0xfff2f6ff, 14) : null);
    }

    private void collapse() {
        if (panel == null) return;
        if (unfolding != null) unfolding.cancel();
        getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(panel.getWindowToken(), 0);
        ((ViewGroup) panel.getParent()).removeView(panel);
        if (openCard != null) setOpen(openCard, false);
        panel = openCard = entry = null;
        unfolding = null;
        findViewById(R.id.navigation).setVisibility(View.VISIBLE);
        if (restoreUndo) findViewById(R.id.undo).setVisibility(View.VISIBLE);
        restoreUndo = false;
        findViewById(R.id.filters).setVisibility(View.VISIBLE);
    }

    private void open(LinearLayout card, View content) {
        openCard = card;
        panel = content;
        if (card != null) setOpen(card, true);
        if (entry != null) {
            findViewById(R.id.navigation).setVisibility(View.GONE);
            restoreUndo = findViewById(R.id.undo).getVisibility() == View.VISIBLE;
            findViewById(R.id.undo).setVisibility(View.GONE);
            if (activity) findViewById(R.id.filters).setVisibility(View.GONE);
        }
        LinearLayout host = card == null ? cards : card;
        host.addView(content, card == null ? 0 : card.getChildCount(), new LinearLayout.LayoutParams(-1, 0));
        ScrollView scroll = findViewById(R.id.scroll);
        int start = scroll.getScrollY();
        content.post(() -> {
            if (panel != content) return;
            content.measure(View.MeasureSpec.makeMeasureSpec(host.getWidth() - host.getPaddingLeft()
                    - host.getPaddingRight(), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
            int height = content.getMeasuredHeight();
            int target = scrollTarget(height, start);
            unfolding = ValueAnimator.ofFloat(0, 1);
            unfolding.setDuration(270);
            unfolding.setInterpolator(new DecelerateInterpolator());
            unfolding.addUpdateListener(animation -> {
                float progress = (float) animation.getAnimatedValue();
                ViewGroup.LayoutParams params = content.getLayoutParams();
                params.height = progress >= 1 ? -2 : Math.round(height * progress);
                content.setLayoutParams(params);
                // Scroll only after layout has made this frame's extra height available.
                // This also handles a one-frame expansion with animations disabled.
                int y = start + Math.round((target - start) * progress);
                scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                    public boolean onPreDraw() {
                        scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                        if (panel == content) scroll.scrollTo(0, y);
                        return true;
                    }
                });
            });
            unfolding.start();
        });
    }

    private int scrollTarget(int height, int start) {
        ScrollView scroll = findViewById(R.id.scroll);
        int top = cards.getTop() + (openCard == null ? 0 : openCard.getTop());
        int row = openCard == null ? 0 : openCard.getHeight() - panel.getHeight();
        return Math.max(0, Math.min(top, Math.max(start, top + row + height - scroll.getHeight())));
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
        collapse();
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
                .setPositiveButton("Edit", (d, i) -> purchase(null, item, null)).show();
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
        if (entry != null) { entry.goBack(); return; }
        if (panel != null) { collapse(); return; }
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
        form.requestFocus(View.FOCUS_FORWARD);
        editor.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        editor.show();
        return editor;
    }

    private Spinner scopePicker(LinearLayout form, Ledger.Scope initial) {
        Spinner scope = spinner(new String[]{"This month only", "This month onward"},
                initial == Ledger.Scope.MONTH ? 0 : 1);
        form.addView(scope);
        return scope;
    }

    private Ledger.Scope scopeOf(Spinner scope) {
        return scope.getSelectedItemPosition() == 0 ? Ledger.Scope.MONTH : Ledger.Scope.ONWARD;
    }

    private void moveBudget() {
        YearMonth selected = month;
        List<Ledger.Bucket> choices = new MonthView(all, selected, null, ZoneId.systemDefault(), plan.targets()).buckets;
        choices.removeIf(b -> !plan.targets().containsKey(b.id));
        LinearLayout form = form();
        String[] labels = new String[choices.size() + 1];
        labels[0] = "From bucket";
        for (int i = 0; i < choices.size(); i++) {
            Ledger.Bucket b = choices.get(i);
            labels[i + 1] = b.name + " · " + balance(b.remaining());
        }
        Spinner from = spinner(labels, 0);
        Spinner to = bucketPicker(choices, 0, "To bucket");
        form.addView(from);
        form.addView(to);
        EditText amount = allocationField(form, currency, R.string.move_amount);
        Spinner scope = scopePicker(form, Ledger.Scope.MONTH);
        AlertDialog dialog = showForm("Move budget · " + selected.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                form, R.string.move);
        dialog.getButton(-1).setOnClickListener(v -> {
            try {
                if (from.getSelectedItemPosition() == 0 || to.getSelectedItemPosition() == 0)
                    throw new IllegalArgumentException("Choose both buckets.");
                Ledger.Bucket source = choices.get(from.getSelectedItemPosition() - 1);
                Ledger.Bucket destination = choices.get(to.getSelectedItemPosition() - 1);
                long cents = Money.cents(amount.getText().toString());
                plan.transfer(source, destination.id, cents);
                Ledger.Scope duration = scopeOf(scope);
                Runnable save = () -> persist(dialog,
                        () -> ledger.transfer(selected, source.id, destination.id, cents, duration), false);
                if (Ledger.ESSENTIAL.equals(source.section)) {
                    new AlertDialog.Builder(this).setTitle("Move money away from essentials?")
                            .setMessage(source.name + " will have "
                                    + balance(source.remaining().subtract(BigInteger.valueOf(cents))) + ".")
                            .setNegativeButton(android.R.string.cancel, null)
                            .setPositiveButton("Move anyway", (d, which) -> save.run()).show();
                } else save.run();
            } catch (IllegalArgumentException e) {
                amount.setError(e.getMessage());
            }
        });
    }

    private void assignTarget(Ledger.Bucket bucket) {
        YearMonth selected = month;
        LinearLayout form = form();
        long available = plan.targets().getOrDefault(bucket.id, 0L) + Math.max(0, plan.unallocated());
        EditText target = allocationField(form, Money.format(BigInteger.valueOf(available), currency)
                + " available this month", R.string.target);
        if (plan.targets().containsKey(bucket.id)) {
            target.setText(decimal(bucket.target));
            target.setSelectAllOnFocus(true);
        }
        Spinner scope = scopePicker(form, Ledger.Scope.ONWARD);
        AlertDialog dialog = showForm(bucket.name + " · " + selected.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                form, R.string.save);
        dialog.getButton(-1).setOnClickListener(v -> {
            try {
                long amount = Money.allocation(target.getText().toString());
                plan.withTarget(bucket.id, amount);
                Ledger.Scope duration = scopeOf(scope);
                persist(dialog, () -> ledger.assignTarget(selected, bucket.id, amount, duration), false);
            } catch (IllegalArgumentException e) {
                target.setError(e.getMessage());
            }
        });
    }

    private void createBucket() {
        if (config == null) return;
        LinearLayout form = form();
        EditText name = field(form, R.string.bucket_hint);
        Spinner section = spinner(SECTIONS, sectionKey.equals(Ledger.OPTIONAL) ? 0 : 1);
        form.addView(section);
        YearMonth from = month;
        Spinner scope = hasVisiblePlan() ? scopePicker(form, Ledger.Scope.ONWARD) : null;
        EditText target;
        if (scope != null) {
            TextView available = label("", 14);
            form.addView(available);
            target = field(form, R.string.target);
            target.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            scope.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    long left = MonthlyPlan.availableForNewBucket(config, all, overrides, from, scopeOf(scope));
                    available.setText(getString(R.string.target_available, Money.format(BigInteger.valueOf(left), currency)));
                }
                public void onNothingSelected(AdapterView<?> parent) {}
            });
        } else target = null;
        AlertDialog dialog = showForm(getString(R.string.create_bucket), form, R.string.create);
        dialog.getButton(-1).setOnClickListener(v -> {
            String value = name.getText().toString().trim();
            if (value.isEmpty()) {
                name.setError(getString(R.string.no_name));
                return;
            }
            String key = section.getSelectedItemPosition() == 0 ? Ledger.OPTIONAL : Ledger.ESSENTIAL;
            Long amount;
            Ledger.Scope duration = scope == null ? Ledger.Scope.ONWARD : scopeOf(scope);
            try {
                amount = target == null ? null : Money.allocation(target.getText().toString());
                if (amount != null && amount > MonthlyPlan.availableForNewBucket(config, all, overrides, from, duration))
                    throw new IllegalArgumentException("Target exceeds unallocated income.");
            } catch (IllegalArgumentException e) {
                target.requestFocus();
                target.setError(e.getMessage());
                return;
            }
            full = 0;
            sectionKey = key;
            persist(dialog, () -> ledger.createBucket(value, key, amount, from, duration), true);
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

    private void purchase(Ledger.Bucket selected, History.Item edit, LinearLayout card) {
        collapse();
        entry = new ExpenseEntry(this, all, currency, selected, edit, new ExpenseEntry.Listener() {
            public void cancel() { collapse(); }

            public void reveal() {
                if (entry == null || unfolding == null || unfolding.isRunning()) return;
                ScrollView scroll = findViewById(R.id.scroll);
                scroll.scrollTo(0, scrollTarget(entry.getHeight(), scroll.getScrollY()));
            }

            public void save(List<Portion> parts, Ledger.Expense expense) {
                if (saving) return;
                saving = true;
                IO.execute(() -> {
                    try {
                        long id = ledger.recordExpense(parts, expense);
                        runOnUiThread(() -> {
                            if (isDestroyed()) return;
                            collapse();
                            if (edit == null) offerUndo(id);
                            else findViewById(R.id.undo).setVisibility(View.GONE);
                            saving = false;
                        });
                        load();
                    } catch (SQLiteException e) {
                        runOnUiThread(() -> {
                            saving = false;
                            Toast.makeText(MainActivity.this, R.string.save_error, Toast.LENGTH_LONG).show();
                        });
                    }
                });
            }
        });
        open(card, entry);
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
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        IO.execute(() -> {
            try {
                write.run();
            } catch (SQLiteException | IllegalArgumentException e) {
                runOnUiThread(() -> {
                    dialog.setCancelable(true);
                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                    String message = e instanceof IllegalArgumentException ? e.getMessage() : getString(R.string.save_error);
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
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
