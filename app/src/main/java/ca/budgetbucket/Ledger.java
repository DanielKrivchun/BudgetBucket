package ca.budgetbucket;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

final class Ledger extends SQLiteOpenHelper {
    record Expense(long id, long cents, long timestamp, String note, String name) {
        Expense(long cents, long timestamp, String note) {
            this(0, cents, timestamp, note, "");
        }
    }

    static final class Bucket {
        final long id;
        final String name;
        final String section;
        final List<Expense> expenses = new ArrayList<>();
        BigInteger total = BigInteger.ZERO;

        Bucket(long id, String name, String section) {
            this.id = id;
            this.name = name;
            this.section = section;
        }

        void add(Expense expense) {
            expenses.add(expense);
            total = total.add(BigInteger.valueOf(expense.cents()));
        }
    }

    Ledger(Context context) {
        super(context, "ledger.db", null, 3);
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        createSettings(db);
        db.execSQL("CREATE TABLE buckets (id INTEGER PRIMARY KEY, name TEXT NOT NULL " +
                "CHECK(length(trim(name)) > 0), section TEXT NOT NULL DEFAULT 'discretionary')");
        db.execSQL("CREATE TABLE purchases (id INTEGER PRIMARY KEY, cents INTEGER NOT NULL " +
                "CHECK(cents > 0), purchased_at INTEGER NOT NULL, note TEXT NOT NULL, name TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE TABLE portions (purchase_id INTEGER NOT NULL REFERENCES purchases(id), " +
                "bucket_id INTEGER NOT NULL REFERENCES buckets(id), cents INTEGER NOT NULL " +
                "CHECK(cents > 0), PRIMARY KEY(bucket_id, purchase_id))");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) db.execSQL("ALTER TABLE purchases ADD COLUMN name TEXT NOT NULL DEFAULT ''");
        if (oldVersion < 2) {
            createSettings(db);
            db.execSQL("UPDATE settings SET ready = 1");
        }
    }

    private void createSettings(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE settings (ready INTEGER, currency TEXT NOT NULL)");
        db.execSQL("INSERT INTO settings VALUES (0, 'CAD')");
    }

    record Settings(boolean ready, String currency) {}

    Settings settings() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT ready, currency FROM settings", null)) {
            c.moveToFirst();
            return new Settings(c.getInt(0) == 1, c.getString(1));
        }
    }

    void setCurrency(String code) {
        getWritableDatabase().execSQL("UPDATE settings SET currency=?", new Object[]{code});
    }

    static final String OPTIONAL = "discretionary";
    static final String ESSENTIAL = "non-discretionary";

    void start(List<Bucket> choices) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (!settings().ready()) {
                for (Bucket b : choices) createBucket(b.name, b.section);
                db.execSQL("UPDATE settings SET ready=1");
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void createBucket(String name, String section) {
        getWritableDatabase().execSQL("INSERT INTO buckets(name, section) VALUES (?, ?)", new Object[]{name, section});
    }

    long recordExpense(List<Portion> portions, Expense expense) {
        Portion.validate(portions, expense.cents());
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            android.content.ContentValues values = new android.content.ContentValues();
            values.put("cents", expense.cents());
            values.put("purchased_at", expense.timestamp());
            values.put("name", expense.name());
            values.put("note", expense.note());
            long id = expense.id();
            if (id == 0) {
                id = db.insertOrThrow("purchases", null, values);
            } else {
                String[] args = {Long.toString(id)};
                if (db.update("purchases", values, "id=?", args) != 1)
                    throw new android.database.sqlite.SQLiteException("Missing purchase");
                db.delete("portions", "purchase_id=?", args);
            }
            for (Portion part : portions) {
                db.execSQL("INSERT INTO portions(purchase_id, bucket_id, cents) VALUES (?, ?, ?)",
                        new Object[]{id, part.bucket().id, part.cents()});
            }
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    void remove(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            String[] args = {Long.toString(id)};
            db.delete("portions", "purchase_id=?", args);
            db.delete("purchases", "id=?", args);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<Bucket> readBuckets() {
        List<Bucket> buckets = new ArrayList<>();
        String query = "SELECT b.id, b.name, s.cents, p.purchased_at, p.note, b.section, p.id, p.name FROM buckets b " +
                "LEFT JOIN portions s ON s.bucket_id = b.id " +
                "LEFT JOIN purchases p ON p.id = s.purchase_id " +
                "ORDER BY b.id DESC, p.purchased_at DESC, p.id DESC";
        try (Cursor rows = getReadableDatabase().rawQuery(query, null)) {
            Bucket bucket = null;
            while (rows.moveToNext()) {
                long id = rows.getLong(0);
                if (bucket == null || bucket.id != id) {
                    bucket = new Bucket(id, rows.getString(1), rows.getString(5));
                    buckets.add(bucket);
                }
                if (!rows.isNull(2)) {
                    bucket.add(new Expense(rows.getLong(6), rows.getLong(2), rows.getLong(3),
                            rows.getString(4), rows.getString(7)));
                }
            }
        }
        return buckets;
    }
}
