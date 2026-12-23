package ca.budgetbucket;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

final class Ledger extends SQLiteOpenHelper {
    record Expense(long cents, long timestamp, String note) {}

    static final class Bucket {
        final long id;
        final String name;
        final List<Expense> expenses = new ArrayList<>();
        BigInteger total = BigInteger.ZERO;

        Bucket(long id, String name) {
            this.id = id;
            this.name = name;
        }

        void add(Expense expense) {
            expenses.add(expense);
            total = total.add(BigInteger.valueOf(expense.cents()));
        }
    }

    Ledger(Context context) {
        super(context, "ledger.db", null, 1);
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE buckets (id INTEGER PRIMARY KEY, name TEXT NOT NULL " +
                "CHECK(length(trim(name)) > 0), section TEXT NOT NULL DEFAULT 'discretionary')");
        db.execSQL("CREATE TABLE purchases (id INTEGER PRIMARY KEY, cents INTEGER NOT NULL " +
                "CHECK(cents > 0), purchased_at INTEGER NOT NULL, note TEXT NOT NULL)");
        db.execSQL("CREATE TABLE portions (purchase_id INTEGER NOT NULL REFERENCES purchases(id), " +
                "bucket_id INTEGER NOT NULL REFERENCES buckets(id), cents INTEGER NOT NULL " +
                "CHECK(cents > 0), PRIMARY KEY(bucket_id, purchase_id))");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Missing migration from " + oldVersion + " to " + newVersion);
    }

    void createBucket(String name) {
        getWritableDatabase().execSQL("INSERT INTO buckets(name) VALUES (?)", new Object[]{name});
    }

    void recordExpense(long bucketId, Expense expense) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("INSERT INTO purchases(cents, purchased_at, note) VALUES (?, ?, ?)",
                    new Object[]{expense.cents(), expense.timestamp(), expense.note()});
            db.execSQL("INSERT INTO portions(purchase_id, bucket_id, cents) VALUES (last_insert_rowid(), ?, ?)",
                    new Object[]{bucketId, expense.cents()});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<Bucket> readBuckets() {
        List<Bucket> buckets = new ArrayList<>();
        String query = "SELECT b.id, b.name, s.cents, p.purchased_at, p.note FROM buckets b " +
                "LEFT JOIN portions s ON s.bucket_id = b.id " +
                "LEFT JOIN purchases p ON p.id = s.purchase_id " +
                "ORDER BY b.id DESC, p.purchased_at DESC, p.id DESC";
        try (Cursor rows = getReadableDatabase().rawQuery(query, null)) {
            Bucket bucket = null;
            while (rows.moveToNext()) {
                long id = rows.getLong(0);
                if (bucket == null || bucket.id != id) {
                    bucket = new Bucket(id, rows.getString(1));
                    buckets.add(bucket);
                }
                if (!rows.isNull(2)) {
                    bucket.add(new Expense(rows.getLong(2), rows.getLong(3), rows.getString(4)));
                }
            }
        }
        return buckets;
    }
}
