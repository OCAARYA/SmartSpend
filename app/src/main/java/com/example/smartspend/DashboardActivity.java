package com.example.smartspend;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Primary SmartSpend home dashboard displaying live Firestore balances, limits, budgets, and alerts.
 */
public class DashboardActivity extends AppCompatActivity {

    private FirebaseUser user;
    private FirebaseFirestore db;

    private View layoutDashboardLoading, layoutDashboardContent;
    private TextView tvGreetingSub, tvGreeting, tvAccountBadge;
    private TextView tvBalance, tvIncome, tvExpense;
    private TextView tvDailyLimit, tvDailyUnit, tvDailyInfo;
    private TextView tvBudgetPercent, tvBudgetInfo, tvBudgetLimit;
    private LinearProgressIndicator progressBudget;
    private LinearLayout layoutRecent;
    private View viewNotifBadge;

    private List<DocumentSnapshot> cachedTransactions = new ArrayList<>();
    private List<DocumentSnapshot> cachedBudgets = new ArrayList<>();
    private Map<String, Long> cachedMonthSpent = new HashMap<>();
    private long cachedBalance = 0L;
    private long cachedIncome = 0L;
    private long cachedExpense = 0L;
    private Date cachedNextAllowance = null;
    private long cachedReserved = 0L;
    private String displayedProfileName = "";
    private List<NotificationsBottomSheet.AlertItem> latestAlerts = new ArrayList<>();

    private boolean hasLoadedOnce = false;
    private int loadGeneration = 0;

    // Coordinated state for the active load generation
    private boolean profileDone = false;
    private boolean transactionsDone = false;
    private boolean budgetsDone = false;
    private boolean dailyDone = false;

    private String pendingProfileName = "";
    private List<DocumentSnapshot> pendingTransactions = new ArrayList<>();
    private List<DocumentSnapshot> pendingBudgets = new ArrayList<>();
    private Map<String, Long> pendingMonthSpent = new HashMap<>();
    private long pendingIncome = 0L;
    private long pendingExpense = 0L;
    private long pendingBalance = 0L;
    private boolean pendingDailyValid = false;
    private Date pendingNextAllowance = null;
    private long pendingReserved = 0L;
    private boolean transactionsSucceeded = false;
    private boolean budgetsSucceeded = false;
    private boolean dailySucceeded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        BottomNav.setup(this, R.id.navHome);

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            goToLogin();
            return;
        }
        db = FirebaseFirestore.getInstance();

        layoutDashboardLoading = findViewById(R.id.layoutDashboardLoading);
        layoutDashboardContent = findViewById(R.id.layoutDashboardContent);
        tvGreetingSub = findViewById(R.id.tvGreetingSub);
        tvGreeting = findViewById(R.id.tvGreeting);
        tvAccountBadge = findViewById(R.id.tvAccountBadge);
        tvBalance = findViewById(R.id.tvBalance);
        tvIncome = findViewById(R.id.tvIncome);
        tvExpense = findViewById(R.id.tvExpense);
        tvDailyLimit = findViewById(R.id.tvDailyLimit);
        tvDailyUnit = findViewById(R.id.tvDailyUnit);
        tvDailyInfo = findViewById(R.id.tvDailyInfo);
        tvBudgetPercent = findViewById(R.id.tvBudgetPercent);
        tvBudgetInfo = findViewById(R.id.tvBudgetInfo);
        tvBudgetLimit = findViewById(R.id.tvBudgetLimit);
        progressBudget = findViewById(R.id.progressBudget);
        layoutRecent = findViewById(R.id.layoutRecent);
        viewNotifBadge = findViewById(R.id.viewNotifBadge);

        if (PrefsHelper.isDarkMode(this)) {
            tvAccountBadge.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_mint)));
            tvAccountBadge.setTextColor(ContextCompat.getColor(this, R.color.text_on_mint));
        }

        updateTimeGreeting();
        applyInitialProfileName();

        findViewById(R.id.btnMascotAvatar).setOnClickListener(v -> openProfile());
        tvAccountBadge.setOnClickListener(v -> openProfile());

        findViewById(R.id.btnNotifications).setOnClickListener(v ->
                NotificationsBottomSheet.show(this, latestAlerts, this::refreshNotificationBadge));

        findViewById(R.id.cardSafeSpend).setOnClickListener(v ->
                startActivity(new Intent(this, SafeSpendActivity.class)));

        findViewById(R.id.cardMonthlyBudget).setOnClickListener(v ->
                startActivity(new Intent(this, BudgetActivity.class)));

        findViewById(R.id.btnQuickAdd).setOnClickListener(v ->
                startActivity(new Intent(this, TransactionActivity.class)));

        findViewById(R.id.tvSeeAll).setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (user != null) {
            updateTimeGreeting();
            loadDashboardData();
        }
    }

    private void updateTimeGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) {
            tvGreetingSub.setText(R.string.dashboard_greeting_morning);
        } else if (hour < 17) {
            tvGreetingSub.setText(R.string.dashboard_greeting_afternoon);
        } else {
            tvGreetingSub.setText(R.string.dashboard_greeting_evening);
        }
    }

    private void applyInitialProfileName() {
        String cachedName = PrefsHelper.getCachedUserName(this, user.getUid());
        if (!cachedName.isEmpty()) {
            applyUserProfile(cachedName);
            return;
        }
        String authName = user.getDisplayName();
        if (authName != null && !authName.trim().isEmpty()) {
            applyUserProfile(authName);
        } else {
            tvGreeting.setText("");
            tvAccountBadge.setText("");
            tvAccountBadge.setVisibility(View.INVISIBLE);
        }
    }

    private void openProfile() {
        startActivity(new Intent(this, ProfileSettingsActivity.class));
    }

    private void applyUserProfile(String fullName) {
        if (fullName == null) return;
        String trimmed = fullName.trim();
        if (trimmed.isEmpty()) return;
        if (trimmed.equals(displayedProfileName)) return;

        displayedProfileName = trimmed;
        String firstName = trimmed.split("\\s+")[0];
        tvGreeting.setText(getString(R.string.dashboard_greeting_name, firstName));
        tvAccountBadge.setText(FinanceUtil.initials(trimmed));
        tvAccountBadge.setVisibility(View.VISIBLE);
    }

    private void loadDashboardData() {
        final int gen = ++loadGeneration;

        String cachedName = PrefsHelper.getCachedUserName(this, user.getUid());
        if (!cachedName.isEmpty()) {
            pendingProfileName = cachedName;
            profileDone = true;
        } else {
            String authName = user.getDisplayName();
            pendingProfileName = authName != null ? authName.trim() : "";
            profileDone = false;
        }

        transactionsDone = false;
        budgetsDone = false;
        dailyDone = false;
        transactionsSucceeded = false;
        budgetsSucceeded = false;
        dailySucceeded = false;

        pendingTransactions = cachedTransactions;
        pendingBudgets = cachedBudgets;
        pendingMonthSpent = cachedMonthSpent;
        pendingIncome = cachedIncome;
        pendingExpense = cachedExpense;
        pendingBalance = cachedBalance;
        pendingNextAllowance = cachedNextAllowance;
        pendingReserved = cachedReserved;
        pendingDailyValid = hasLoadedOnce;

        // 1. User profile
        db.collection("users").document(user.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    if (!isCurrentGeneration(gen)) return;
                    String name = doc.getString("name");
                    if (name != null && !name.trim().isEmpty()) {
                        String trimmed = name.trim();
                        PrefsHelper.setCachedUserName(this, user.getUid(), trimmed);
                        pendingProfileName = trimmed;
                    }
                })
                .addOnCompleteListener(task -> {
                    if (!isCurrentGeneration(gen)) return;
                    profileDone = true;
                    if (hasLoadedOnce && !pendingProfileName.isEmpty()) {
                        applyUserProfile(pendingProfileName);
                    }
                    renderDashboardIfReady(gen);
                });

        // 2. Transactions
        db.collection("users").document(user.getUid()).collection("transactions")
                .orderBy("date", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!isCurrentGeneration(gen)) return;
                    List<DocumentSnapshot> docs = snapshot.getDocuments();
                    Date start = FinanceUtil.monthStart();
                    Date end = FinanceUtil.nextMonthStart();

                    long income = 0;
                    long expense = 0;
                    Map<String, Long> monthSpent = new HashMap<>();

                    for (DocumentSnapshot doc : docs) {
                        Long amount = doc.getLong("amount");
                        String type = doc.getString("type");
                        String category = doc.getString("category");
                        Date date = doc.getDate("date");
                        if (amount == null || type == null) continue;

                        if ("income".equals(type)) {
                            income += amount;
                        } else {
                            expense += amount;
                            if (date != null && category != null
                                    && !date.before(start) && date.before(end)) {
                                monthSpent.put(category,
                                        monthSpent.getOrDefault(category, 0L) + amount);
                            }
                        }
                    }

                    pendingTransactions = docs;
                    pendingMonthSpent = monthSpent;
                    pendingIncome = income;
                    pendingExpense = expense;
                    pendingBalance = income - expense;
                    transactionsSucceeded = true;
                })
                .addOnFailureListener(e -> {
                    if (!isCurrentGeneration(gen)) return;
                    Toast.makeText(this, "Failed to load data: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                })
                .addOnCompleteListener(task -> {
                    if (!isCurrentGeneration(gen)) return;
                    transactionsDone = true;
                    renderDashboardIfReady(gen);
                });

        // 3. Monthly Budgets (fetched in parallel with transactions)
        BudgetHelper.ensureCurrentMonth(db, user.getUid(), () -> {
            if (!isCurrentGeneration(gen)) return;
            db.collection("users").document(user.getUid()).collection("budgets")
                    .whereEqualTo("period", FinanceUtil.currentPeriod())
                    .get()
                    .addOnSuccessListener(snap -> {
                        if (!isCurrentGeneration(gen)) return;
                        pendingBudgets = snap.getDocuments();
                        budgetsSucceeded = true;
                    })
                    .addOnCompleteListener(task -> {
                        if (!isCurrentGeneration(gen)) return;
                        budgetsDone = true;
                        renderDashboardIfReady(gen);
                    });
        });

        // 4. Safe-to-Spend Settings (fetched in parallel)
        db.collection("users").document(user.getUid())
                .collection("settings").document("finance")
                .get()
                .addOnSuccessListener(doc -> {
                    if (!isCurrentGeneration(gen)) return;
                    Date next = doc.getDate("nextAllowanceDate");
                    Long reserved = doc.getLong("reservedExpenses");
                    long reservedAmount = reserved == null ? 0L : reserved;

                    pendingNextAllowance = next;
                    pendingReserved = reservedAmount;
                    pendingDailyValid = doc.exists() && next != null;
                    dailySucceeded = true;
                })
                .addOnCompleteListener(task -> {
                    if (!isCurrentGeneration(gen)) return;
                    dailyDone = true;
                    renderDashboardIfReady(gen);
                });
    }

    private boolean isCurrentGeneration(int gen) {
        return gen == loadGeneration && !isFinishing() && !isDestroyed();
    }

    private void renderDashboardIfReady(int gen) {
        if (!isCurrentGeneration(gen)) return;
        if (!profileDone || !transactionsDone || !budgetsDone || !dailyDone) return;

        // Apply greeting & account badge
        if (!pendingProfileName.isEmpty()) {
            applyUserProfile(pendingProfileName);
        } else if (displayedProfileName.isEmpty()) {
            tvGreeting.setText(R.string.dashboard_greeting_neutral);
            tvAccountBadge.setText("");
            tvAccountBadge.setVisibility(View.INVISIBLE);
        }

        if (!hasLoadedOnce) {
            hasLoadedOnce = true;
            if (layoutDashboardLoading != null) layoutDashboardLoading.setVisibility(View.GONE);
            if (layoutDashboardContent != null) layoutDashboardContent.setVisibility(View.VISIBLE);
        }

        // Apply transactions & balance
        if (transactionsSucceeded || !hasLoadedOnce) {
            cachedTransactions = pendingTransactions;
            cachedMonthSpent = pendingMonthSpent;
            cachedIncome = pendingIncome;
            cachedExpense = pendingExpense;
            cachedBalance = pendingBalance;
        }
        tvBalance.setText(FinanceUtil.rupiah(cachedBalance));
        tvIncome.setText(FinanceUtil.rupiah(cachedIncome));
        tvExpense.setText(FinanceUtil.rupiah(cachedExpense));
        showRecent(cachedTransactions);

        // Apply monthly budgets (after layoutDashboardContent is VISIBLE so LinearProgressIndicator measures & draws accurately)
        if (budgetsSucceeded) {
            cachedBudgets = pendingBudgets;
        }
        renderBudgetCard(cachedBudgets, cachedMonthSpent);

        // Apply Safe-to-Spend daily limit
        if (dailySucceeded) {
            cachedNextAllowance = pendingNextAllowance;
            cachedReserved = pendingReserved;
        }
        renderDailyLimit(cachedBalance, pendingDailyValid || cachedNextAllowance != null,
                cachedNextAllowance, cachedReserved);

        refreshAlerts();
    }

    private void renderBudgetCard(List<DocumentSnapshot> budgets, Map<String, Long> monthSpent) {
        long totalLimit = 0;
        long totalSpent = 0;
        for (DocumentSnapshot d : budgets) {
            Long limit = d.getLong("limitAmount");
            String category = d.getString("category");
            if (limit == null || category == null) continue;
            totalLimit += limit;
            totalSpent += monthSpent.getOrDefault(category, 0L);
        }

        if (totalLimit == 0) {
            tvBudgetPercent.setText("-");
            progressBudget.setProgress(0);
            progressBudget.setIndicatorColor(
                    ContextCompat.getColor(this, R.color.brand_mint));
            tvBudgetInfo.setText(R.string.dashboard_budget_none);
            tvBudgetLimit.setText("");
            return;
        }

        int percent = FinanceUtil.percent(totalSpent, totalLimit);
        int capped = Math.min(100, percent);
        tvBudgetPercent.setText(percent + "% used");
        progressBudget.setProgressCompat(capped, false);

        int barColorRes = percent >= 90
                ? R.color.brand_coral
                : (percent >= 75 ? R.color.brand_gold : R.color.brand_mint);
        progressBudget.setIndicatorColor(ContextCompat.getColor(this, barColorRes));

        tvBudgetInfo.setText("Spent " + FinanceUtil.rupiah(totalSpent));
        tvBudgetLimit.setText("Limit " + FinanceUtil.rupiah(totalLimit));
    }

    private void renderDailyLimit(long balance, boolean hasConfig, Date next, long reservedAmount) {
        if (!hasConfig || next == null) {
            tvDailyLimit.setText(R.string.dashboard_setup);
            tvDailyLimit.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvDailyUnit.setVisibility(View.GONE);
            tvDailyInfo.setText(R.string.dashboard_safe_spend_setup_hint);
            return;
        }

        long days = FinanceUtil.daysUntil(next);
        if (days <= 0) {
            tvDailyLimit.setText(R.string.dashboard_setup);
            tvDailyLimit.setTextColor(ContextCompat.getColor(this, R.color.brand_gold_dark));
            tvDailyUnit.setVisibility(View.GONE);
            tvDailyInfo.setText("Allowance day · Update in Daily");
            return;
        }

        long daily = Math.max(0,
                Math.round((double) (balance - reservedAmount) / days));
        tvDailyLimit.setText(FinanceUtil.rupiah(daily));
        tvDailyLimit.setTextColor(ContextCompat.getColor(this,
                PrefsHelper.isDarkMode(this) ? R.color.brand_mint : R.color.text_primary));
        tvDailyUnit.setVisibility(View.VISIBLE);
        tvDailyInfo.setText(days + (days == 1 ? " day left" : " days left")
                + (reservedAmount > 0 ? " · " + FinanceUtil.rupiah(reservedAmount) + " reserved" : ""));
    }

    private void refreshAlerts() {
        latestAlerts = NotificationsBottomSheet.buildAlerts(
                cachedTransactions,
                cachedBudgets,
                cachedMonthSpent,
                cachedBalance,
                cachedNextAllowance,
                cachedReserved
        );
        refreshNotificationBadge();
    }

    private void refreshNotificationBadge() {
        viewNotifBadge.setVisibility(
                NotificationsBottomSheet.hasUnread(this, latestAlerts) ? View.VISIBLE : View.GONE);
    }

    private void showRecent(List<DocumentSnapshot> docs) {
        layoutRecent.removeAllViews();

        if (docs.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            int pad = Math.round(24 * getResources().getDisplayMetrics().density);
            emptyBox.setPadding(pad, pad, pad, pad);

            TextView title = new TextView(this);
            title.setText(R.string.dashboard_empty_title);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(14);
            title.setGravity(Gravity.CENTER);
            title.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(
                    this, R.font.plus_jakarta_sans_bold));

            TextView sub = new TextView(this);
            sub.setText(R.string.dashboard_empty_sub);
            sub.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            sub.setTextSize(12);
            sub.setGravity(Gravity.CENTER);
            sub.setPadding(0, Math.round(4 * getResources().getDisplayMetrics().density), 0, 0);

            emptyBox.addView(title);
            emptyBox.addView(sub);
            layoutRecent.addView(emptyBox);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        int count = Math.min(4, docs.size());
        int dividerColor = ContextCompat.getColor(this, R.color.divider_subtle);
        int dividerHeight = Math.max(1, Math.round(getResources().getDisplayMetrics().density));

        for (int i = 0; i < count; i++) {
            DocumentSnapshot doc = docs.get(i);
            Long amount = doc.getLong("amount");
            String type = doc.getString("type");
            String category = doc.getString("category");
            String note = doc.getString("note");
            Date date = doc.getDate("date");
            if (amount == null || type == null) continue;

            if (i > 0) {
                View divider = new View(this);
                divider.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dividerHeight));
                divider.setBackgroundColor(dividerColor);
                layoutRecent.addView(divider);
            }

            View row = inflater.inflate(R.layout.item_transaction, layoutRecent, false);
            ImageView icon = row.findViewById(R.id.ivItemIcon);
            View iconTile = row.findViewById(R.id.flItemIcon);
            TextView title = row.findViewById(R.id.tvItemTitle);
            TextView sub = row.findViewById(R.id.tvItemSub);
            TextView amountView = row.findViewById(R.id.tvItemAmount);

            boolean isIncome = "income".equals(type);
            CategoryStyle.applyTo(icon, iconTile, category);

            String displayCategory = category != null ? category : "Other";
            title.setText(note != null && !note.isEmpty() ? note : displayCategory);
            String dateLabel = FinanceUtil.friendlyDateLabel(date);
            sub.setText(dateLabel.isEmpty() ? displayCategory : displayCategory + " · " + dateLabel);
            amountView.setText((isIncome ? "+" : "-") + FinanceUtil.rupiah(amount));
            amountView.setTextColor(ContextCompat.getColor(
                    this, isIncome ? R.color.brand_mint : R.color.text_primary));

            String docId = doc.getId();
            row.setOnClickListener(v -> startActivity(
                    new Intent(this, TransactionActivity.class)
                            .putExtra(TransactionActivity.EXTRA_ID, docId)));

            layoutRecent.addView(row);
        }
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
