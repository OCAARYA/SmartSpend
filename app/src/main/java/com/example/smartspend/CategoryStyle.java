package com.example.smartspend;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Maps existing Firestore category names to icons, tile tints, and semantic chart colors.
 */
public final class CategoryStyle {

    public static final class Style {
        @DrawableRes public final int iconRes;
        @ColorRes public final int bgColorRes;
        @ColorRes public final int fgColorRes;
        @ColorRes public final int accentColorRes;

        public Style(@DrawableRes int iconRes,
                     @ColorRes int bgColorRes,
                     @ColorRes int fgColorRes,
                     @ColorRes int accentColorRes) {
            this.iconRes = iconRes;
            this.bgColorRes = bgColorRes;
            this.fgColorRes = fgColorRes;
            this.accentColorRes = accentColorRes;
        }
    }

    private static final Style DEFAULT_STYLE = new Style(
            R.drawable.ic_cat_other,
            R.color.cat_other_bg,
            R.color.cat_other_fg,
            R.color.brand_slate
    );

    private static final Map<String, Style> STYLES = new HashMap<>();

    static {
        STYLES.put("food", new Style(
                R.drawable.ic_cat_food,
                R.color.cat_food_bg,
                R.color.cat_food_fg,
                R.color.brand_gold));
        STYLES.put("transport", new Style(
                R.drawable.ic_cat_transport,
                R.color.cat_transport_bg,
                R.color.cat_transport_fg,
                R.color.brand_sky));
        STYLES.put("entertainment", new Style(
                R.drawable.ic_cat_entertainment,
                R.color.cat_entertainment_bg,
                R.color.cat_entertainment_fg,
                R.color.brand_coral));
        STYLES.put("academic", new Style(
                R.drawable.ic_cat_academic,
                R.color.cat_academic_bg,
                R.color.cat_academic_fg,
                R.color.brand_teal));
        STYLES.put("internet", new Style(
                R.drawable.ic_cat_internet,
                R.color.cat_internet_bg,
                R.color.cat_internet_fg,
                R.color.brand_mint));
        STYLES.put("allowance", new Style(
                R.drawable.ic_cat_allowance,
                R.color.cat_allowance_bg,
                R.color.cat_allowance_fg,
                R.color.brand_mint));
        STYLES.put("part-time", new Style(
                R.drawable.ic_cat_parttime,
                R.color.cat_parttime_bg,
                R.color.cat_parttime_fg,
                R.color.brand_sky));
        STYLES.put("scholarship", new Style(
                R.drawable.ic_cat_scholarship,
                R.color.cat_scholarship_bg,
                R.color.cat_scholarship_fg,
                R.color.brand_gold));
        STYLES.put("other", DEFAULT_STYLE);
    }

    private CategoryStyle() {
    }

    public static Style of(String category) {
        if (category == null) return DEFAULT_STYLE;
        Style match = STYLES.get(category.trim().toLowerCase(Locale.US));
        return match != null ? match : DEFAULT_STYLE;
    }

    public static int accentColor(Context context, String category) {
        return ContextCompat.getColor(context, of(category).accentColorRes);
    }

    public static void applyTo(ImageView iconView, View tileContainer, String category) {
        Context context = iconView.getContext();
        Style style = of(category);
        iconView.setImageResource(style.iconRes);
        ImageViewCompat.setImageTintList(
                iconView,
                ColorStateList.valueOf(ContextCompat.getColor(context, style.fgColorRes))
        );
        if (tileContainer != null) {
            tileContainer.setBackgroundResource(R.drawable.bg_category_tile);
            tileContainer.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(context, style.bgColorRes))
            );
        }
    }
}
