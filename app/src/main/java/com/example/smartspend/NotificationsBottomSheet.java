package com.example.smartspend;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Generates and displays live financial notifications derived from existing Firestore records.
 */
public final class NotificationsBottomSheet {

    public static final class AlertItem {
        public final String title;
        public final String message;
        public final String timeLabel;
        @ColorRes public final int dotColorRes;

        public AlertItem(String title, String message, String timeLabel, @ColorRes int dotColorRes) {
            this.title = title;
            this.message = message;
            this.timeLabel = timeLabel;
            this.dotColorRes = dotColorRes;
        }
    }

    private NotificationsBottomSheet() {
    }

    public static List<AlertItem> buildAlerts(
            List<DocumentSnapshot> transactions,
            List<DocumentSnapshot> budgets,
            Map<String, Long> monthSpent,
            long balance,
            Date nextAllowanceDate,
            long reservedExpenses) {

        List<AlertItem> alerts = new ArrayList<>();

        // 1. Budget over-limit (>=100%) and warning (80-99%) alerts
        if (budgets != null) {
            for (DocumentSnapshot b : budgets) {
                String category = b.getString("category");
                Long limit = b.getLong("limitAmount");
                if (category == null || limit == null || limit <= 0) continue;

                long used = monthSpent.getOrDefault(category, 0L);
                int pct = FinanceUtil.percent(used, limit);
                if (pct >= 100) {
                    alerts.add(new AlertItem(
                            category + " Budget Reached (" + pct + "%)",
                            FinanceUtil.rupiah(used) + " of " + FinanceUtil.rupiah(limit) + " used.",
                            "This month",
                            R.color.brand_coral));
                } else if (pct >= 80) {
                    alerts.add(new AlertItem(
                            category + " Budget at " + pct + "%",
                            FinanceUtil.rupiah(used) + " of " + FinanceUtil.rupiah(limit) + " used.",
                            "This month",
                            R.color.brand_gold));
                }
            }
        }

        // 2. Safe-to-Spend status alerts
        if (nextAllowanceDate == null) {
            alerts.add(new AlertItem(
                    "Set Safe-to-Spend",
                    "Set your next allowance date and reserve in Daily.",
                    "Reminder",
                    R.color.brand_sky));
        } else {
            long days = FinanceUtil.daysUntil(nextAllowanceDate);
            if (days <= 0) {
                alerts.add(new AlertItem(
                        "Allowance Day Arrived",
                        "Update your next allowance date in Daily.",
                        "Today",
                        R.color.brand_gold));
            } else {
                long available = balance - reservedExpenses;
                long daily = Math.max(0, Math.round((double) available / days));
                if (available < 0) {
                    alerts.add(new AlertItem(
                            "Balance Below Essential Reserve",
                            "Balance (" + FinanceUtil.rupiah(balance)
                                    + ") is below reserve ("
                                    + FinanceUtil.rupiah(reservedExpenses) + ").",
                            "Alert",
                            R.color.brand_coral));
                } else if (daily < 20_000L) {
                    alerts.add(new AlertItem(
                            "Tight Daily Budget: " + FinanceUtil.rupiah(daily),
                            FinanceUtil.rupiah(daily) + "/day for " + days
                                    + " days. Prioritize essentials.",
                            "Today",
                            R.color.brand_gold));
                } else {
                    alerts.add(new AlertItem(
                            "Safe-to-Spend Ready",
                            "Daily limit: " + FinanceUtil.rupiah(daily)
                                    + " for " + days + " days.",
                            "Today",
                            R.color.brand_mint));
                }
            }
        }

        // 3. Latest transaction activity
        if (transactions != null && !transactions.isEmpty()) {
            DocumentSnapshot latest = transactions.get(0);
            Long amount = latest.getLong("amount");
            String type = latest.getString("type");
            String category = latest.getString("category");
            String note = latest.getString("note");
            Date date = latest.getDate("date");
            if (amount != null && type != null) {
                boolean isIncome = "income".equals(type);
                String label = (note != null && !note.isEmpty()) ? note : (category != null ? category : "Transaction");
                alerts.add(new AlertItem(
                        isIncome ? "Income Recorded" : "Latest Expense Logged",
                        label + " (" + (isIncome ? "+" : "-") + FinanceUtil.rupiah(amount) + ")",
                        FinanceUtil.friendlyDateLabel(date),
                        isIncome ? R.color.brand_mint : R.color.brand_sky));
            }
        }

        return alerts;
    }

    public static String fingerprint(List<AlertItem> alerts) {
        StringBuilder sb = new StringBuilder();
        for (AlertItem item : alerts) {
            sb.append(item.title).append('|').append(item.message).append(';');
        }
        return Integer.toHexString(sb.toString().hashCode());
    }

    public static boolean hasUnread(Context context, List<AlertItem> alerts) {
        if (alerts == null || alerts.isEmpty()) return false;
        String current = fingerprint(alerts);
        return !current.equals(PrefsHelper.getReadNotificationHash(context));
    }

    public static void show(Context context, List<AlertItem> alerts, Runnable onMarkedRead) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.sheet_notifications, null);
        dialog.setContentView(view);

        LinearLayout list = view.findViewById(R.id.layoutNotifList);
        TextView tvUnread = view.findViewById(R.id.tvNotifUnreadCount);
        View btnReadAll = view.findViewById(R.id.btnReadAllNotif);
        View btnClose = view.findViewById(R.id.btnCloseNotif);

        boolean unread = hasUnread(context, alerts);
        if (unread) {
            tvUnread.setVisibility(View.VISIBLE);
            tvUnread.setText("· " + alerts.size() + " new");
            btnReadAll.setVisibility(View.VISIBLE);
        } else {
            tvUnread.setVisibility(View.GONE);
            btnReadAll.setVisibility(View.GONE);
        }

        LayoutInflater inflater = LayoutInflater.from(context);
        if (alerts == null || alerts.isEmpty()) {
            View empty = inflater.inflate(R.layout.item_notification, list, false);
            empty.findViewById(R.id.viewNotifDot).setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.brand_mint)));
            ((TextView) empty.findViewById(R.id.tvNotifTitle))
                    .setText(R.string.notifications_empty_title);
            ((TextView) empty.findViewById(R.id.tvNotifMessage))
                    .setText(R.string.notifications_empty_sub);
            ((TextView) empty.findViewById(R.id.tvNotifTime)).setText("");
            list.addView(empty);
        } else {
            for (AlertItem item : alerts) {
                View card = inflater.inflate(R.layout.item_notification, list, false);
                card.findViewById(R.id.viewNotifDot).setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(context, item.dotColorRes)));
                ((TextView) card.findViewById(R.id.tvNotifTitle)).setText(item.title);
                ((TextView) card.findViewById(R.id.tvNotifMessage)).setText(item.message);
                ((TextView) card.findViewById(R.id.tvNotifTime)).setText(item.timeLabel);
                list.addView(card);
            }
        }

        btnReadAll.setOnClickListener(v -> {
            PrefsHelper.setReadNotificationHash(context, fingerprint(alerts));
            tvUnread.setVisibility(View.GONE);
            btnReadAll.setVisibility(View.GONE);
            if (onMarkedRead != null) onMarkedRead.run();
        });

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }
}
