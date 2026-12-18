package com.example.smartspend;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Financial analytics screen backed by live Firestore transactions and budgets.
 */
public class AnalyticsActivity extends AppCompatActivity {

    private FirebaseUser user;
    private FirebaseFirestore db;

    private View layoutAnalyticsLoading, layoutAnalyticsContent;
    private PieChartView pie;
    private WeeklyBarChartView weeklyBarChart;
    private TextView tvTotal, tvTopCategory, tvReducible, tvReducibleInfo;
    private TextView tvAnalyticsIncome, tvAnalyticsExpense, tvAnalyticsExpenseSub;
    private TextView tvTrendSelected, tvBudgetUtilPercent;
    private LinearLayout layoutLegend, layoutBudgetUtil;

    private final String[] trendDayKeys = new String[7];
    private final String[] trendDayLabels = new String[7];
    private final String[] trendShortLabels = new String[7];
    private final long[] trendAmounts = new long[7];

    private boolean isLoading = false;
    private boolean transactionsDone = false;
    private boolean budgetsDone = false;
    private long loadedMonthIncome = 0L;
    private long loadedMonthExpense = 0L;
    private long loadedReducible = 0L;
    private Map<String, Long> loadedSpent = new HashMap<>();
    private Map<String, Long> loadedReducibleByCat = new HashMap<>();
    private List<DocumentSnapshot> loadedBudgets = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PrefsHelper.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analytics);

        BottomNav.setup(this, R.id.navAnalytics);

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        db = FirebaseFirestore.getInstance();

        layoutAnalyticsLoading = findViewById(R.id.layoutAnalyticsLoading);
        layoutAnalyticsContent = findViewById(R.id.layoutAnalyticsContent);
        pie = findViewById(R.id.pieChart);
        weeklyBarChart = findViewById(R.id.weeklyBarChart);
        layoutLegend = findViewById(R.id.layoutLegend);
        layoutBudgetUtil = findViewById(R.id.layoutBudgetUtil);
        tvTotal = findViewById(R.id.tvTotal);
        tvTopCategory = findViewById(R.id.tvTopCategory);
        tvReducible = findViewById(R.id.tvReducible);
        tvReducibleInfo = findViewById(R.id.tvReducibleInfo);
        tvAnalyticsIncome = findViewById(R.id.tvAnalyticsIncome);
        tvAnalyticsExpense = findViewById(R.id.tvAnalyticsExpense);
        tvAnalyticsExpenseSub = findViewById(R.id.tvAnalyticsExpenseSub);
        tvTrendSelected = findViewById(R.id.tvTrendSelected);
        tvBudgetUtilPercent = findViewById(R.id.tvBudgetUtilPercent);

        String month = new SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(new Date());
        ((TextView) findViewById(R.id.tvPeriod))
                .setText(getString(R.string.analytics_subtitle, month));

        weeklyBarChart.setOnDaySelectedListener(idx -> {
            if (idx >= 0 && idx < 7) {
                tvTrendSelected.setText(trendDayLabels[idx] + ": "
                        + FinanceUtil.rupiah(trendAmounts[idx]));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (user != null && !isLoading) loadData();
    }

    private void prepareTrendDays() {
        SimpleDateFormat keyFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat shortFmt = new SimpleDateFormat("d", Locale.US);
        for (int i = 0; i < 7; i++) {
            Date d = FinanceUtil.daysFromToday(i - 6);
            trendDayKeys[i] = keyFmt.format(d);
            trendShortLabels[i] = shortFmt.format(d);
            trendDayLabels[i] = FinanceUtil.friendlyDateLabel(d);
            trendAmounts[i] = 0L;
        }
    }

    private void loadData() {
        isLoading = true;
        transactionsDone = false;
        budgetsDone = false;
        loadedMonthIncome = 0L;
        loadedMonthExpense = 0L;
        loadedReducible = 0L;
        loadedSpent = new HashMap<>();
        loadedReducibleByCat = new HashMap<>();
        loadedBudgets = new ArrayList<>();

        prepareTrendDays();

        Date monthStart = FinanceUtil.monthStart();
        Date sevenDayStart = FinanceUtil.daysFromToday(-6);
        Date queryStart = sevenDayStart.before(monthStart) ? sevenDayStart : monthStart;
        Date nextMonthStart = FinanceUtil.nextMonthStart();

        SimpleDateFormat keyFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        db.collection("users").document(user.getUid()).collection("transactions")
                .whereGreaterThanOrEqualTo("date", queryStart)
                .whereLessThan("date", nextMonthStart)
                .get()
                .addOnSuccessListener(snap -> {
                    long monthIncome = 0L;
                    long monthExpense = 0L;
                    Map<String, Long> spent = new HashMap<>();
                    Map<String, Long> reducibleByCategory = new HashMap<>();
                    long reducible = 0L;

                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Long amount = d.getLong("amount");
                        String type = d.getString("type");
                        String category = d.getString("category");
                        Date date = d.getDate("date");
                        if (amount == null || type == null) continue;

                        boolean inCurrentMonth = date != null
                                && !date.before(monthStart)
                                && date.before(nextMonthStart);

                        if ("income".equals(type)) {
                            if (inCurrentMonth) monthIncome += amount;
                            continue;
                        }

                        if (!"expense".equals(type)) continue;

                        // 7-Day Spending Trend (across month boundary if needed)
                        if (date != null) {
                            String dayKey = keyFmt.format(date);
                            for (int i = 0; i < 7; i++) {
                                if (trendDayKeys[i].equals(dayKey)) {
                                    trendAmounts[i] += amount;
                                    break;
                                }
                            }
                        }

                        if (inCurrentMonth && category != null) {
                            monthExpense += amount;
                            spent.put(category, spent.getOrDefault(category, 0L) + amount);

                            Long priority = d.getLong("priority");
                            if (priority != null && priority <= 2) {
                                reducible += amount;
                                reducibleByCategory.put(category,
                                        reducibleByCategory.getOrDefault(category, 0L) + amount);
                            }
                        }
                    }

                    loadedMonthIncome = monthIncome;
                    loadedMonthExpense = monthExpense;
                    loadedSpent = spent;
                    loadedReducible = reducible;
                    loadedReducibleByCat = reducibleByCategory;
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Failed to load data: " + e.getMessage(),
                        Toast.LENGTH_LONG).show())
                .addOnCompleteListener(task -> {
                    if (isFinishing() || isDestroyed()) return;
                    transactionsDone = true;
                    renderAllIfReady();
                });

        BudgetHelper.ensureCurrentMonth(db, user.getUid(), () -> {
            if (isFinishing() || isDestroyed()) return;
            db.collection("users").document(user.getUid()).collection("budgets")
                    .whereEqualTo("period", FinanceUtil.currentPeriod())
                    .get()
                    .addOnSuccessListener(snap -> loadedBudgets = snap.getDocuments())
                    .addOnCompleteListener(task -> {
                        if (isFinishing() || isDestroyed()) return;
                        budgetsDone = true;
                        renderAllIfReady();
                    });
        });
    }

    private void renderAllIfReady() {
        if (!transactionsDone || !budgetsDone) return;
        isLoading = false;

        renderSummary(loadedMonthIncome, loadedMonthExpense);
        renderCategoryDonut(loadedSpent, loadedReducible, loadedReducibleByCat);
        renderTrendChart();
        renderBudgetUtilization(loadedBudgets, loadedSpent);

        layoutAnalyticsLoading.setVisibility(View.GONE);
        layoutAnalyticsContent.setVisibility(View.VISIBLE);
    }

    private void renderSummary(long monthIncome, long monthExpense) {
        tvAnalyticsIncome.setText(FinanceUtil.rupiah(monthIncome));
        tvAnalyticsExpense.setText(FinanceUtil.rupiah(monthExpense));
        if (monthIncome > 0) {
            int ratio = FinanceUtil.percent(monthExpense, monthIncome);
            tvAnalyticsExpenseSub.setText(ratio + "% of income");
        } else {
            tvAnalyticsExpenseSub.setText(monthExpense > 0 ? "No income logged" : "No expenses yet");
        }
    }

    private void renderCategoryDonut(Map<String, Long> spent, long reducible,
                                     Map<String, Long> reducibleByCategory) {
        layoutLegend.removeAllViews();

        if (spent.isEmpty()) {
            pie.setData(new float[0], new int[0]);
            tvTotal.setText(FinanceUtil.rupiah(0));
            tvTopCategory.setText("-");
            tvReducible.setText(FinanceUtil.rupiah(0));
            tvReducibleInfo.setText("No expenses recorded this month.");

            TextView empty = new TextView(this);
            empty.setText("No expense data yet.");
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            empty.setTextSize(12);
            layoutLegend.addView(empty);
            return;
        }

        List<Map.Entry<String, Long>> entries = new ArrayList<>(spent.entrySet());
        entries.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));

        long total = 0;
        for (Map.Entry<String, Long> e : entries) {
            total += e.getValue();
        }

        float[] values = new float[entries.size()];
        int[] colors = new int[entries.size()];
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < entries.size(); i++) {
            Map.Entry<String, Long> e = entries.get(i);
            int color = CategoryStyle.accentColor(this, e.getKey());

            values[i] = e.getValue();
            colors[i] = color;

            View row = inflater.inflate(R.layout.item_legend, layoutLegend, false);
            View dot = row.findViewById(R.id.viewDot);
            TextView name = row.findViewById(R.id.tvLegendName);
            TextView percent = row.findViewById(R.id.tvLegendPercent);

            dot.setBackgroundTintList(ColorStateList.valueOf(color));
            name.setText(e.getKey());
            percent.setText(Math.round(e.getValue() * 100.0 / total) + "%");

            layoutLegend.addView(row);
        }

        pie.setData(values, colors);
        tvTotal.setText(FinanceUtil.compactRupiah(total));

        Map.Entry<String, Long> top = entries.get(0);
        tvTopCategory.setText(top.getKey() + " · " + FinanceUtil.rupiah(top.getValue()));

        showReducible(total, reducible, reducibleByCategory);
    }

    private void renderTrendChart() {
        weeklyBarChart.setData(trendShortLabels, trendAmounts, 6);
        tvTrendSelected.setText(trendDayLabels[6] + ": " + FinanceUtil.rupiah(trendAmounts[6]));
    }

    private void renderBudgetUtilization(List<DocumentSnapshot> budgets, Map<String, Long> spent) {
        layoutBudgetUtil.removeAllViews();
        if (budgets.isEmpty()) {
            tvBudgetUtilPercent.setText("-");
            TextView empty = new TextView(this);
            empty.setText("No budgets set this month.");
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            empty.setTextSize(12);
            layoutBudgetUtil.addView(empty);
            return;
        }

        long totalLimit = 0;
        long totalSpent = 0;
        float density = getResources().getDisplayMetrics().density;

        for (DocumentSnapshot d : budgets) {
            String category = d.getString("category");
            Long limit = d.getLong("limitAmount");
            if (category == null || limit == null || limit <= 0) continue;

            long used = spent.getOrDefault(category, 0L);
            totalLimit += limit;
            totalSpent += used;

            int pct = FinanceUtil.percent(used, limit);
            boolean isOver = used > limit;

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * density);
            item.setLayoutParams(lp);

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);

            TextView catTv = new TextView(this);
            catTv.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            catTv.setText(category);
            catTv.setTextSize(12);
            catTv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            catTv.setTypeface(ResourcesCompat.getFont(this, R.font.plus_jakarta_sans_semibold));

            TextView valTv = new TextView(this);
            valTv.setText(FinanceUtil.rupiah(used) + " / "
                    + FinanceUtil.rupiah(limit) + " (" + pct + "%)");
            valTv.setTextSize(11);
            valTv.setFontFeatureSettings("tnum");
            valTv.setTextColor(ContextCompat.getColor(
                    this, isOver ? R.color.brand_coral : R.color.text_secondary));

            topRow.addView(catTv);
            topRow.addView(valTv);

            LinearProgressIndicator bar = new LinearProgressIndicator(this);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            barLp.topMargin = Math.round(5 * density);
            bar.setLayoutParams(barLp);
            bar.setTrackThickness(Math.round(7 * density));
            bar.setTrackCornerRadius(Math.round(4 * density));
            bar.setTrackColor(ContextCompat.getColor(this, R.color.track_subtle));
            bar.setIndicatorColor(isOver
                    ? ContextCompat.getColor(this, R.color.brand_coral)
                    : CategoryStyle.accentColor(this, category));
            bar.setProgress(Math.min(100, pct));

            item.addView(topRow);
            item.addView(bar);
            layoutBudgetUtil.addView(item);
        }

        int overall = FinanceUtil.percent(totalSpent, totalLimit);
        tvBudgetUtilPercent.setText(overall + "% of limit");
        tvBudgetUtilPercent.setTextColor(ContextCompat.getColor(
                this, overall >= 100 ? R.color.brand_coral : R.color.brand_mint));
    }

    private void showReducible(long total, long reducible,
                               Map<String, Long> reducibleByCategory) {
        tvReducible.setText(FinanceUtil.rupiah(reducible));

        if (reducible == 0) {
            tvReducibleInfo.setText(
                    "Mark low-priority expenses as \"Can wait\" to estimate potential savings.");
            return;
        }

        String topCategory = "";
        long topAmount = 0;

        for (Map.Entry<String, Long> e : reducibleByCategory.entrySet()) {
            if (e.getValue() > topAmount) {
                topAmount = e.getValue();
                topCategory = e.getKey();
            }
        }

        long percent = Math.round(reducible * 100.0 / total);

        tvReducibleInfo.setText(percent + "% of expenses · Highest in " + topCategory);
    }
}
