package ca.budgetbucket;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.math.BigInteger;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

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
        final Long target;
        final YearMonth from;
        final TreeMap<YearMonth, Long> schedule = new TreeMap<>();

        final List<Expense> expenses = new ArrayList<>();
        BigInteger total = BigInteger.ZERO;

        Bucket(long id, String name, String section) {
            this(id, name, section, null, null);
        }

        Bucket(long id, String name, String section, Long target, YearMonth from) {
            this.target = target;
            this.from = from;
            if (from != null && target != null) schedule.put(from, target);
            this.id = id;
            this.name = name;
            this.section = section;
        }

        BigInteger remaining() {
            return BigInteger.valueOf(target).subtract(total);
        }

        void add(Expense expense) {
            expenses.add(expense);
            total = total.add(BigInteger.valueOf(expense.cents()));
        }
    }

    private final Clock clock;

    Ledger(Context context) {
        this(context, "ledger.db", Clock.systemDefaultZone());
    }

    Ledger(Context context, String database, Clock clock) {
        super(context, database, null, 7);
        this.clock = clock;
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
        addPlanColumns(db);
        addMode(db);
        addIncome(db);
        addSchedules(db);
        addTargetChanges(db);
    }

    private void addTargetChanges(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE target_changes (month TEXT NOT NULL, bucket_id INTEGER NOT NULL REFERENCES buckets(id), "
                + "target INTEGER NOT NULL CHECK(target >= 0), PRIMARY KEY(month, bucket_id))");
    }

    private void addIncome(SQLiteDatabase db) {
        for (String table : new String[]{"settings", "month_plans"}) {
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN goal INTEGER NOT NULL DEFAULT 0 CHECK(goal >= 0)");
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN percentage INTEGER NOT NULL DEFAULT 0");
        }
        db.execSQL("ALTER TABLE month_plans ADD COLUMN actual INTEGER CHECK(actual >= 0)");
    }

    private void addSchedules(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE schedules (id INTEGER PRIMARY KEY, bucket_id INTEGER NOT NULL REFERENCES buckets(id), "
                + "name TEXT NOT NULL, cents INTEGER NOT NULL CHECK(cents > 0), start TEXT NOT NULL, "
                + "frequency TEXT NOT NULL, posted INTEGER NOT NULL DEFAULT 0)");
    }

    private void addMode(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE settings ADD COLUMN budgeting INTEGER NOT NULL DEFAULT 0");
        db.execSQL("UPDATE settings SET budgeting=1 WHERE income IS NOT NULL");
        // A row with NULL income suppresses the ongoing plan for just this month.
        db.execSQL("CREATE TABLE month_plans (month TEXT PRIMARY KEY, income INTEGER CHECK(income >= 0))");
        db.execSQL("CREATE TABLE month_targets (month TEXT NOT NULL REFERENCES month_plans(month) ON DELETE CASCADE, "
                + "bucket_id INTEGER NOT NULL REFERENCES buckets(id), target INTEGER NOT NULL CHECK(target >= 0), "
                + "PRIMARY KEY(month, bucket_id))");
    }

    private void addPlanColumns(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE settings ADD COLUMN income INTEGER CHECK(income >= 0)");
        db.execSQL("ALTER TABLE settings ADD COLUMN plan_from TEXT");
        db.execSQL("ALTER TABLE buckets ADD COLUMN target INTEGER CHECK(target >= 0)");
        db.execSQL("ALTER TABLE buckets ADD COLUMN target_from TEXT");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) db.execSQL("ALTER TABLE purchases ADD COLUMN name TEXT NOT NULL DEFAULT ''");
        if (oldVersion < 2) {
            createSettings(db);
            db.execSQL("UPDATE settings SET ready = 1");
        }
        if (oldVersion < 4) addPlanColumns(db);
        if (oldVersion < 5) addMode(db);
        if (oldVersion < 6) {
            addIncome(db);
            addSchedules(db);
        }
        if (oldVersion < 7) addTargetChanges(db);
    }

    private void createSettings(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE settings (ready INTEGER, currency TEXT NOT NULL)");
        db.execSQL("INSERT INTO settings VALUES (0, 'CAD')");
    }

    record Settings(boolean ready, String currency, Long income, YearMonth from, boolean budgeting, SavingsGoal goal) {
        Settings(boolean ready, String currency, Long income, YearMonth from, boolean budgeting) {
            this(ready, currency, income, from, budgeting, SavingsGoal.NONE);
        }
    }

    Settings settings() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT ready, currency, income, plan_from, budgeting, goal, percentage FROM settings", null)) {
            c.moveToFirst();
            return new Settings(c.getInt(0) == 1, c.getString(1),
                    c.isNull(2) ? null : c.getLong(2), c.isNull(3) ? null : YearMonth.parse(c.getString(3)), c.getInt(4) == 1,
                    new SavingsGoal(c.getLong(5), c.getInt(6) == 1));
        }
    }

    void setBudgeting(boolean enabled) {
        getWritableDatabase().execSQL("UPDATE settings SET budgeting=?", new Object[]{enabled ? 1 : 0});
    }

    void planMonth(YearMonth month, long income, List<Bucket> choices) {
        planMonth(month, income, choices, SavingsGoal.NONE);
    }

    void planMonth(YearMonth month, long income, List<Bucket> choices, SavingsGoal goal) {
        if (MonthView.unallocated(income - goal.reserve(income), choices).signum() < 0)
            throw new IllegalArgumentException("Targets exceed income available after savings.");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (settings().income() == null) {
                db.execSQL("UPDATE settings SET budgeting=1, income=?, plan_from=?, goal=?, percentage=?",
                        new Object[]{income, month.toString(), goal.value(), goal.percentage() ? 1 : 0});
                for (Bucket b : choices) {
                    db.execSQL("UPDATE buckets SET target=?, target_from=? WHERE id=?",
                            new Object[]{b.target, month.toString(), b.id});
                }
            } else {
                Map<Long, Long> targets = new HashMap<>();
                for (Bucket b : choices) targets.put(b.id, b.target);
                replaceMonth(db, month, new MonthlyPlan(income, targets, goal, null));
                setBudgeting(true);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void updateIncome(YearMonth month, long projected, SavingsGoal goal, Long actual) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            MonthlyPlan plan = MonthlyPlan.resolve(settings(), readBuckets(), monthOverrides(), month);
            if (plan == null) throw new IllegalArgumentException("Reopen the month to set a plan.");
            replaceMonth(db, month, plan.withIncome(projected, goal, actual));
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void assignTarget(YearMonth month, long bucketId, long target) {
        assignTarget(month, bucketId, target, Scope.ONWARD);
    }

    void assignTarget(YearMonth month, long bucketId, long target, Scope scope) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Settings config = settings();
            List<Bucket> all = readBuckets();
            Map<YearMonth, MonthlyPlan> overrides = monthOverrides();
            MonthlyPlan plan = MonthlyPlan.resolve(config, all, overrides, month);
            if (!config.budgeting() || plan == null || all.stream().noneMatch(b -> b.id == bucketId))
                throw new IllegalArgumentException("The plan has changed. Reopen the month.");
            MonthlyPlan edited = plan.withTarget(bucketId, target);
            if (scope == Scope.MONTH || overrides.containsKey(month)) replaceMonth(db, month, edited);
            if (scope == Scope.ONWARD)
                changeOnward(db, month, config, all, overrides, p -> p.withTarget(bucketId, target), bucketId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    enum Scope { MONTH, ONWARD }

    void transfer(YearMonth month, long from, long to, long amount) {
        transfer(month, from, to, amount, Scope.MONTH);
    }

    void transfer(YearMonth month, long from, long to, long amount, Scope scope) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Settings config = settings();
            List<Bucket> all = readBuckets();
            Map<YearMonth, MonthlyPlan> overrides = monthOverrides();
            MonthlyPlan plan = MonthlyPlan.resolve(config, all, overrides, month);
            if (!config.budgeting() || plan == null)
                throw new IllegalArgumentException("Reopen a month with a budget.");
            Bucket source = new MonthView(all, month, null, java.time.ZoneId.systemDefault(), plan.targets())
                    .buckets.stream().filter(b -> b.id == from).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Choose a source bucket."));
            MonthlyPlan moved = plan.transfer(source, to, amount);
            if (scope == Scope.MONTH || overrides.containsKey(month)) replaceMonth(db, month, moved);
            if (scope == Scope.ONWARD) {
                Bucket unspent = new Bucket(from, source.name, source.section);
                changeOnward(db, month, config, all, overrides, p -> p.transfer(unspent, to, amount), from, to);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // Apply the adjustment to each distinct plan, never copy a one-off balance to the next month.
    private void changeOnward(SQLiteDatabase db, YearMonth month, Settings config, List<Bucket> all,
                              Map<YearMonth, MonthlyPlan> overrides, UnaryOperator<MonthlyPlan> change, long... ids) {
        for (YearMonth date : MonthlyPlan.boundaries(all, month)) {
            MonthlyPlan base = new MonthlyPlan(config.income(), MonthlyPlan.ongoingTargets(all, date), config.goal(), null);
            MonthlyPlan updated = change.apply(base);
            for (long id : ids) {
                if (date.equals(month) || all.stream().anyMatch(b -> b.id == id && b.schedule.containsKey(date))) {
                    db.execSQL("INSERT OR REPLACE INTO target_changes VALUES (?, ?, ?)",
                            new Object[]{date.toString(), id, updated.targets().get(id)});
                }
            }
        }
        overrides.forEach((date, plan) -> {
            if (date.isAfter(month) && plan != null) replaceMonth(db, date, change.apply(plan));
        });
    }

    private void replaceMonth(SQLiteDatabase db, YearMonth month, MonthlyPlan plan) {
        db.execSQL("INSERT OR REPLACE INTO month_plans (month, income, goal, percentage, actual) VALUES (?, ?, ?, ?, ?)",
                new Object[]{month.toString(), plan.income(), plan.goal().value(), plan.goal().percentage() ? 1 : 0, plan.actual()});
        plan.targets().forEach((id, target) -> insertTarget(db, month, id, target));
    }

    private void insertTarget(SQLiteDatabase db, YearMonth month, long id, long target) {
        db.execSQL("INSERT INTO month_targets VALUES (?, ?, ?)", new Object[]{month.toString(), id, target});
    }

    void resetPlan(YearMonth month) {
        // REPLACE cascades only to the selected month's explicit targets.
        getWritableDatabase().execSQL("INSERT OR REPLACE INTO month_plans (month, income) VALUES (?, NULL)",
                new Object[]{month.toString()});
    }

    Map<YearMonth, MonthlyPlan> monthOverrides() {
        Map<YearMonth, MonthlyPlan> plans = new HashMap<>();
        String query = "SELECT m.month, m.income, t.bucket_id, t.target, m.goal, m.percentage, m.actual FROM month_plans m "
                + "LEFT JOIN month_targets t ON m.month=t.month";
        try (Cursor c = getReadableDatabase().rawQuery(query, null)) {
            while (c.moveToNext()) {
                YearMonth month = YearMonth.parse(c.getString(0));
                if (c.isNull(1)) {
                    plans.put(month, null);
                } else {
                    MonthlyPlan plan = plans.computeIfAbsent(month, k -> new MonthlyPlan(c.getLong(1), new HashMap<>(),
                            new SavingsGoal(c.getLong(4), c.getInt(5) == 1), c.isNull(6) ? null : c.getLong(6)));
                    if (!c.isNull(2)) plan.targets().put(c.getLong(2), c.getLong(3));
                }
            }
        }
        return plans;
    }

    void setCurrency(String code) {
        getWritableDatabase().execSQL("UPDATE settings SET currency=?", new Object[]{code});
    }

    static final String OPTIONAL = "discretionary";
    static final String ESSENTIAL = "non-discretionary";

    void start(List<Bucket> choices) {
        start(choices, null, null);
    }

    void start(List<Bucket> choices, Long income, YearMonth from) {
        start(choices, income, from, SavingsGoal.NONE);
    }

    void start(List<Bucket> choices, Long income, YearMonth from, SavingsGoal goal) {
        if (income != null && MonthView.unallocated(income - goal.reserve(income), choices).signum() < 0)
            throw new IllegalArgumentException("Targets exceed income available after savings.");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (!settings().ready()) {
                for (Bucket b : choices) insertBucket(db, b.name, b.section, b.target, from);
                db.execSQL("UPDATE settings SET ready=1, income=?, plan_from=?, budgeting=?, goal=?, percentage=?",
                        new Object[]{income, from == null ? null : from.toString(), income == null ? 0 : 1,
                                goal.value(), goal.percentage() ? 1 : 0});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void createBucket(String name, String section) {
        createBucket(name, section, null, YearMonth.now());
    }

    void createBucket(String name, String section, Long target, YearMonth from) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Settings config = settings();
            Map<YearMonth, MonthlyPlan> overrides = config.budgeting() ? monthOverrides() : java.util.Collections.emptyMap();
            List<Bucket> buckets = config.budgeting() ? readBuckets() : java.util.Collections.emptyList();
            MonthlyPlan plan = config.budgeting() ? MonthlyPlan.resolve(config, buckets, overrides, from) : null;
            if (plan != null) {
                if (target == null) throw new IllegalArgumentException("Enter a target.");
                if (target > plan.availableForNewBucket(buckets, from, overrides.containsKey(from)))
                    throw new IllegalArgumentException("Target exceeds unallocated income.");
            }
            if (plan != null && overrides.containsKey(from)) {
                long id = insertBucket(db, name, section, null, null);
                insertTarget(db, from, id, target);
            } else {
                insertBucket(db, name, section, target, target == null ? null : from);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private long insertBucket(SQLiteDatabase db, String name, String section, Long target, YearMonth from) {
        android.content.ContentValues values = new android.content.ContentValues();
        values.put("name", name);
        values.put("section", section);
        values.put("target", target);
        values.put("target_from", from == null ? null : from.toString());
        return db.insertOrThrow("buckets", null, values);
    }

    record Schedule(long id, Bucket bucket, String name, long cents, LocalDate start, Frequency frequency, long posted) {
        LocalDate next() { return frequency.date(start, posted); }
    }

    List<Schedule> schedules() {
        return schedules(getReadableDatabase());
    }

    private List<Schedule> schedules(SQLiteDatabase db) {
        List<Schedule> result = new ArrayList<>();
        String query = "SELECT s.id, b.id, b.name, b.section, s.name, s.cents, s.start, s.frequency, s.posted "
                + "FROM schedules s JOIN buckets b ON s.bucket_id=b.id ORDER BY s.id";
        try (Cursor rows = db.rawQuery(query, null)) {
            while (rows.moveToNext()) {
                Bucket bucket = new Bucket(rows.getLong(1), rows.getString(2), rows.getString(3));
                result.add(new Schedule(rows.getLong(0), bucket, rows.getString(4), rows.getLong(5),
                        LocalDate.parse(rows.getString(6)), Frequency.valueOf(rows.getString(7)), rows.getLong(8)));
            }
        }
        return result;
    }

    void stopSchedule(long id) {
        getWritableDatabase().delete("schedules", "id=?", new String[]{Long.toString(id)});
    }

    void schedule(long bucketId, String name, long cents, LocalDate start, Frequency frequency) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("INSERT INTO schedules(bucket_id, name, cents, start, frequency) VALUES (?, ?, ?, ?, ?)",
                    new Object[]{bucketId, name, cents, start.toString(), frequency.name()});
            postDue(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    @Override public void onOpen(SQLiteDatabase db) {
        catchUp(db);
    }

    void catchUp() {
        catchUp(getWritableDatabase());
    }

    private void catchUp(SQLiteDatabase db) {
        db.beginTransaction();
        try {
            postDue(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // Advance the count in the same transaction as the purchases. Edits and
    // removals to posted purchases must never make an occurrence due again.
    private void postDue(SQLiteDatabase db) {
        LocalDate today = LocalDate.now(clock);
        for (Schedule schedule : schedules(db)) {
            long posted = schedule.posted();
            LocalDate due = schedule.next();
            while (!due.isAfter(today)) {
                long time = due.atStartOfDay(clock.getZone()).toInstant().toEpochMilli();
                writeExpense(db, java.util.Collections.singletonList(new Portion(schedule.bucket(), schedule.cents())),
                        new Expense(0, schedule.cents(), time, "", schedule.name()));
                due = schedule.frequency().date(schedule.start(), ++posted);
            }
            if (posted != schedule.posted()) {
                db.execSQL("UPDATE schedules SET posted=? WHERE id=?", new Object[]{posted, schedule.id()});
            }
        }
    }

    long recordExpense(List<Portion> portions, Expense expense) {
        Portion.validate(portions, expense.cents());
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long id = writeExpense(db, portions, expense);
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    private long writeExpense(SQLiteDatabase db, List<Portion> portions, Expense expense) {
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
        return id;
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
        Map<Long, Bucket> byId = new HashMap<>();
        String query = "SELECT b.id, b.name, s.cents, p.purchased_at, p.note, b.section, p.id, p.name, b.target, b.target_from FROM buckets b " +
                "LEFT JOIN portions s ON s.bucket_id = b.id " +
                "LEFT JOIN purchases p ON p.id = s.purchase_id " +
                "ORDER BY b.id DESC, p.purchased_at DESC, p.id DESC";
        try (Cursor rows = getReadableDatabase().rawQuery(query, null)) {
            Bucket bucket = null;
            while (rows.moveToNext()) {
                long id = rows.getLong(0);
                if (bucket == null || bucket.id != id) {
                    bucket = new Bucket(id, rows.getString(1), rows.getString(5),
                            rows.isNull(8) ? null : rows.getLong(8),
                            rows.isNull(9) ? null : YearMonth.parse(rows.getString(9)));
                    buckets.add(bucket);
                    byId.put(id, bucket);
                }
                if (!rows.isNull(2)) {
                    bucket.add(new Expense(rows.getLong(6), rows.getLong(2), rows.getLong(3),
                            rows.getString(4), rows.getString(7)));
                }
            }
        }
        try (Cursor rows = getReadableDatabase().rawQuery("SELECT month, bucket_id, target FROM target_changes", null)) {
            while (rows.moveToNext()) {
                byId.get(rows.getLong(1)).schedule.put(YearMonth.parse(rows.getString(0)), rows.getLong(2));
            }
        }
        return buckets;
    }
}
