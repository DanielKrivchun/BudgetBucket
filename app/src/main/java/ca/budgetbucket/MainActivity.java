package ca.budgetbucket;

import android.app.Activity;
import android.app.AlertDialog;
import android.database.sqlite.SQLiteException;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.math.BigInteger;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final DateFormat dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private Ledger ledger;
    private LinearLayout cards;
    private AlertDialog editor;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ledger = new Ledger(getApplicationContext());
        setContentView(R.layout.home);
        cards = findViewById(R.id.cards);
        findViewById(R.id.create).setOnClickListener(v -> openEditor(null));
        IO.execute(this::load);
    }

    @Override protected void onDestroy() {
        if (editor != null) editor.dismiss();
        IO.execute(ledger::close);
        super.onDestroy();
    }

    private void load() {
        try {
            List<Ledger.Bucket> buckets = ledger.readBuckets();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                cards.removeAllViews();
                if (buckets.isEmpty()) {
                    showMessage(R.string.empty, () -> openEditor(null));
                }
                for (Ledger.Bucket bucket : buckets) renderBucket(bucket);
            });
        } catch (SQLiteException e) {
            runOnUiThread(() -> showMessage(R.string.load_error, () -> IO.execute(this::load)));
        }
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
        ((TextView) card.findViewById(R.id.total)).setText(Money.format(bucket.total));
        Button add = card.findViewById(R.id.add);
        add.setContentDescription(getString(R.string.add_expense, bucket.name));
        add.setOnClickListener(v -> openEditor(bucket));
        for (Ledger.Expense expense : bucket.expenses) {
            View row = getLayoutInflater().inflate(R.layout.expense, card, false);
            ((TextView) row.findViewById(R.id.time)).setText(dates.format(new Date(expense.timestamp())));
            ((TextView) row.findViewById(R.id.amount)).setText(Money.format(BigInteger.valueOf(expense.cents())));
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
        if (bucket != null) {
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
                persist(dialog, () -> ledger.createBucket(value), true);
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
