package ca.budgetbucket;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.Drawable;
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

    static int icon(String name) {
        return switch (name.toLowerCase(Locale.ROOT).trim()) {
            case "restaurants", "restaurant", "dining out", "food" -> R.drawable.dining;
            case "coffee", "cafe" -> R.drawable.coffee;
            case "shopping" -> R.drawable.shopping;
            case "games", "gaming" -> R.drawable.games;
            case "movies", "culture", "entertainment" -> R.drawable.ticket;
            case "rent", "housing", "mortgage" -> R.drawable.house;
            case "groceries" -> R.drawable.groceries;
            case "utilities", "electricity" -> R.drawable.utilities;
            default -> R.drawable.pocket;
        };
    }
}
