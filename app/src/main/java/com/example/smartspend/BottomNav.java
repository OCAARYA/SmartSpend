package com.example.smartspend;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;

/**
 * Configures the floating rounded pill-dock bottom navigation across main destinations.
 */
public class BottomNav {

    public static void setup(Activity activity, int activeId) {
        View container = activity.findViewById(R.id.bottomNavContainer);
        if (container != null) {
            final int padStart = container.getPaddingStart();
            final int padTop = container.getPaddingTop();
            final int padEnd = container.getPaddingEnd();
            final int baseBottom = container.getPaddingBottom();
            ViewCompat.setOnApplyWindowInsetsListener(container, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPaddingRelative(padStart, padTop, padEnd, baseBottom + bars.bottom);
                return insets;
            });
            ViewCompat.requestApplyInsets(container);
        }

        int[] tabIds = {R.id.navHome, R.id.navAdd, R.id.navBudget,
                R.id.navDaily, R.id.navAnalytics};
        int[] iconIds = {R.id.iconNavHome, R.id.iconNavAdd, R.id.iconNavBudget,
                R.id.iconNavDaily, R.id.iconNavAnalytics};
        int[] labelIds = {R.id.labelNavHome, R.id.labelNavAdd, R.id.labelNavBudget,
                R.id.labelNavDaily, R.id.labelNavAnalytics};
        Class<?>[] targets = {DashboardActivity.class, TransactionActivity.class,
                BudgetActivity.class, SafeSpendActivity.class, AnalyticsActivity.class};

        int activeColor = ContextCompat.getColor(activity, R.color.text_on_mint);
        int inactiveColor = ContextCompat.getColor(activity, R.color.bottom_nav_inactive);
        int pillHeightPx = Math.round(44 * activity.getResources().getDisplayMetrics().density);
        int activePadH = Math.round(14 * activity.getResources().getDisplayMetrics().density);
        int inactivePadH = Math.round(10 * activity.getResources().getDisplayMetrics().density);

        for (int i = 0; i < tabIds.length; i++) {
            LinearLayout tab = activity.findViewById(tabIds[i]);
            ImageView icon = activity.findViewById(iconIds[i]);
            TextView label = activity.findViewById(labelIds[i]);
            if (tab == null || icon == null || label == null) continue;

            boolean isActive = tabIds[i] == activeId;
            Class<?> target = targets[i];

            LinearLayout.LayoutParams params = isActive
                    ? new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, pillHeightPx)
                    : new LinearLayout.LayoutParams(0, pillHeightPx, 1f);
            tab.setLayoutParams(params);
            tab.setPaddingRelative(
                    isActive ? activePadH : inactivePadH,
                    0,
                    isActive ? activePadH : inactivePadH,
                    0
            );

            if (isActive) {
                tab.setBackgroundResource(R.drawable.bg_nav_pill_active);
            } else {
                tab.setBackground(null);
            }

            ImageViewCompat.setImageTintList(
                    icon,
                    ColorStateList.valueOf(isActive ? activeColor : inactiveColor)
            );
            label.setTextColor(activeColor);
            label.setVisibility(isActive ? View.VISIBLE : View.GONE);

            tab.setOnClickListener(v -> {
                if (!isActive) open(activity, target);
            });
        }
    }

    private static void open(Activity activity, Class<?> target) {
        Intent intent = new Intent(activity, target);
        if (target == DashboardActivity.class) {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else {
            activity.startActivity(intent);
            if (!(activity instanceof DashboardActivity)) {
                activity.finish();
            }
        }
        activity.overridePendingTransition(0, 0);
    }
}
