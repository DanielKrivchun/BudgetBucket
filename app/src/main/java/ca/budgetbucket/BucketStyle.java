package ca.budgetbucket;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.LayerDrawable;
import android.widget.TextView;
import java.util.Locale;

final class BucketStyle {
    static final int BLUE = 0xff315cce;
    static final int INK = 0xff152039;

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static void weight(TextView view, int weight) {
        view.setTypeface(view.getResources().getFont(R.font.inter));
        view.setFontVariationSettings("'wght' " + weight);
    }

    static GradientDrawable rounded(Context context, int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(context, radius));
        return shape;
    }

    static Drawable toggle(Context context, boolean open) {
        return new InsetDrawable(rounded(context, open ? BLUE : 0xffeaf0ff, 16), dp(context, 8));
    }

    private record Icon(int glyph, int color) {}

    static Drawable icon(Context context, String name, double fraction) {
        Icon icon = artwork(name);
        Drawable base = context.getDrawable(R.drawable.silhouette).mutate();
        base.setTint(icon.color());
        base.setAlpha(102);
        Drawable glyph = context.getDrawable(icon.glyph());
        if (fraction >= 1) return new LayerDrawable(new Drawable[]{base, glyph});

        Drawable faint = context.getDrawable(R.drawable.silhouette).mutate();
        faint.setTint(icon.color());
        faint.setAlpha(24);
        base.setAlpha(86);
        ClipDrawable fill = new ClipDrawable(base, android.view.Gravity.BOTTOM, ClipDrawable.VERTICAL);
        fill.setLevel((int) Math.round(10000 * Math.max(0, fraction)));
        return new LayerDrawable(new Drawable[]{faint, fill, glyph});
    }

    private static Icon artwork(String name) {
        return switch (name.toLowerCase(Locale.ROOT).trim()) {
            case "restaurants", "restaurant", "dining out", "food" -> new Icon(R.drawable.dining, 0xff008477);
            case "coffee", "cafe" -> new Icon(R.drawable.coffee, 0xff428326);
            case "shopping" -> new Icon(R.drawable.shopping, 0xffE86511);
            case "games", "gaming" -> new Icon(R.drawable.games, 0xffCF2844);
            case "movies", "culture", "entertainment" -> new Icon(R.drawable.ticket, 0xff7040DB);
            case "rent", "housing", "mortgage" -> new Icon(R.drawable.house, 0xff315CCE);
            case "groceries" -> new Icon(R.drawable.groceries, 0xff168369);
            case "utilities", "electricity" -> new Icon(R.drawable.utilities, 0xffA65B10);
            default -> new Icon(R.drawable.pocket, 0xff315CCE);
        };
    }
}
